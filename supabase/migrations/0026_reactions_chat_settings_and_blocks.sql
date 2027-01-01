-- EchoTalks Migration 0026:
-- Telegram-style message reactions (unique per person/emoji, max 3 with oldest eviction),
-- shared per-conversation settings (theme, wallpaper, nicknames, disappearing timer),
-- silent restrictions (Message requests), room reaction controls, and server-side block enforcement.

-- 1. Helper: check whether two users have an active block in either direction
create or replace function public.is_user_pair_blocked(user_one uuid, user_two uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1
        from public.blocks b
        where (b.blocker_id = user_one and b.blocked_id = user_two)
           or (b.blocker_id = user_two and b.blocked_id = user_one)
    );
$$;

-- 2. Room reaction policy columns (admin-configurable)
alter table public.rooms
    add column if not exists reactions_enabled boolean not null default true,
    add column if not exists allowed_reaction_emojis text[] default null;

-- 3. Per-user message reactions (no new message created, synced via Realtime)
create table if not exists public.message_reactions (
    id uuid primary key default gen_random_uuid(),
    message_kind text not null check (message_kind in ('dm', 'room')),
    message_id uuid not null,
    conversation_id uuid null references public.conversations(id) on delete cascade,
    room_id text null references public.rooms(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    emoji text not null check (char_length(emoji) between 1 and 32),
    created_at timestamptz not null default now(),
    constraint message_reactions_unique_user_emoji unique (message_kind, message_id, user_id, emoji),
    constraint message_reactions_scope_check check (
        (message_kind = 'dm' and conversation_id is not null) or
        (message_kind = 'room' and room_id is not null)
    )
);

create index if not exists idx_message_reactions_message
    on public.message_reactions (message_kind, message_id, created_at desc);

create index if not exists idx_message_reactions_conv
    on public.message_reactions (conversation_id, created_at desc)
    where conversation_id is not null;

create index if not exists idx_message_reactions_room
    on public.message_reactions (room_id, created_at desc)
    where room_id is not null;

-- Enforce max 3 reactions per user per message (4th replaces oldest)
create or replace function public.enforce_message_reaction_limit()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    delete from public.message_reactions
    where id in (
        select id
        from public.message_reactions
        where message_kind = new.message_kind
          and message_id = new.message_id
          and user_id = new.user_id
          and id <> new.id
        order by created_at desc, id desc
        offset 2
    );
    return new;
end;
$$;

drop trigger if exists trg_enforce_message_reaction_limit on public.message_reactions;
create trigger trg_enforce_message_reaction_limit
    before insert on public.message_reactions
    for each row
    execute function public.enforce_message_reaction_limit();

-- Enforce room reaction settings (enabled + allowed emoji list)
create or replace function public.enforce_room_reaction_policy()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    v_enabled boolean;
    v_allowed text[];
begin
    if new.message_kind = 'room' and new.room_id is not null then
        select r.reactions_enabled, r.allowed_reaction_emojis
        into v_enabled, v_allowed
        from public.rooms r
        where r.id = new.room_id;

        if coalesce(v_enabled, true) = false then
            raise exception 'Reactions are disabled in this group';
        end if;

        if v_allowed is not null and array_length(v_allowed, 1) > 0 then
            if not (new.emoji = any(v_allowed)) then
                raise exception 'This emoji is not allowed in this group';
            end if;
        end if;
    end if;
    return new;
end;
$$;

drop trigger if exists trg_enforce_room_reaction_policy on public.message_reactions;
create trigger trg_enforce_room_reaction_policy
    before insert on public.message_reactions
    for each row
    execute function public.enforce_room_reaction_policy();

alter table public.message_reactions enable row level security;

drop policy if exists "message_reactions_select_member" on public.message_reactions;
create policy "message_reactions_select_member"
    on public.message_reactions
    for select
    using (
        auth.uid() is not null and (
            (
                message_kind = 'dm'
                and exists (
                    select 1 from public.conversations c
                    where c.id = message_reactions.conversation_id
                      and (c.user_a = auth.uid() or c.user_b = auth.uid())
                )
            )
            or (
                message_kind = 'room'
                and exists (
                    select 1 from public.room_members rm
                    where rm.room_id = message_reactions.room_id
                      and rm.user_id = auth.uid()
                )
            )
        )
    );

drop policy if exists "message_reactions_insert_member_unblocked" on public.message_reactions;
create policy "message_reactions_insert_member_unblocked"
    on public.message_reactions
    for insert
    with check (
        auth.uid() is not null
        and user_id = auth.uid()
        and (
            (
                message_kind = 'dm'
                and exists (
                    select 1 from public.conversations c
                    where c.id = message_reactions.conversation_id
                      and (c.user_a = auth.uid() or c.user_b = auth.uid())
                      and not public.is_user_pair_blocked(c.user_a, c.user_b)
                )
            )
            or (
                message_kind = 'room'
                and exists (
                    select 1 from public.room_members rm
                    where rm.room_id = message_reactions.room_id
                      and rm.user_id = auth.uid()
                )
            )
        )
    );

drop policy if exists "message_reactions_delete_own" on public.message_reactions;
create policy "message_reactions_delete_own"
    on public.message_reactions
    for delete
    using (auth.uid() = user_id);

-- 4. Shared conversation settings (visible & editable by both unblocked members)
create table if not exists public.chat_shared_settings (
    conversation_id uuid primary key references public.conversations(id) on delete cascade,
    user_a_nickname text null check (user_a_nickname is null or char_length(user_a_nickname) <= 48),
    user_b_nickname text null check (user_b_nickname is null or char_length(user_b_nickname) <= 48),
    theme_id text not null default 'default' check (char_length(theme_id) <= 64),
    wallpaper_id text not null default 'default' check (char_length(wallpaper_id) <= 128),
    disappearing_seconds integer null check (disappearing_seconds is null or disappearing_seconds >= 0),
    updated_at timestamptz not null default now(),
    updated_by uuid null references auth.users(id) on delete set null
);

alter table public.chat_shared_settings enable row level security;

drop policy if exists "chat_shared_settings_select_member" on public.chat_shared_settings;
create policy "chat_shared_settings_select_member"
    on public.chat_shared_settings
    for select
    using (
        exists (
            select 1 from public.conversations c
            where c.id = chat_shared_settings.conversation_id
              and (c.user_a = auth.uid() or c.user_b = auth.uid())
        )
    );

drop policy if exists "chat_shared_settings_upsert_member_unblocked" on public.chat_shared_settings;
create policy "chat_shared_settings_upsert_member_unblocked"
    on public.chat_shared_settings
    for all
    using (
        exists (
            select 1 from public.conversations c
            where c.id = chat_shared_settings.conversation_id
              and (c.user_a = auth.uid() or c.user_b = auth.uid())
              and not public.is_user_pair_blocked(c.user_a, c.user_b)
        )
    )
    with check (
        exists (
            select 1 from public.conversations c
            where c.id = chat_shared_settings.conversation_id
              and (c.user_a = auth.uid() or c.user_b = auth.uid())
              and not public.is_user_pair_blocked(c.user_a, c.user_b)
        )
    );

-- 5. Silent restrictions (moves chat to Message requests without notifying target)
create table if not exists public.user_restrictions (
    user_id uuid not null references auth.users(id) on delete cascade,
    restricted_user_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (user_id, restricted_user_id),
    constraint user_restrictions_not_self check (user_id <> restricted_user_id)
);

alter table public.user_restrictions enable row level security;

drop policy if exists "user_restrictions_owner_all" on public.user_restrictions;
create policy "user_restrictions_owner_all"
    on public.user_restrictions
    for all
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- 6. Server-side block enforcement on direct_messages (stops send & reaction updates even after restart)
drop policy if exists "direct_messages_insert_unblocked" on public.direct_messages;
create policy "direct_messages_insert_unblocked"
    on public.direct_messages
    for insert
    with check (
        auth.uid() = sender_id
        and exists (
            select 1 from public.conversations c
            where c.id = direct_messages.conversation_id
              and (c.user_a = auth.uid() or c.user_b = auth.uid())
              and not public.is_user_pair_blocked(c.user_a, c.user_b)
        )
    );

drop policy if exists "direct_messages_update_unblocked" on public.direct_messages;
create policy "direct_messages_update_unblocked"
    on public.direct_messages
    for update
    using (
        exists (
            select 1 from public.conversations c
            where c.id = direct_messages.conversation_id
              and (c.user_a = auth.uid() or c.user_b = auth.uid())
              and not public.is_user_pair_blocked(c.user_a, c.user_b)
        )
    );

-- 7. Realtime publication registration (safe/idempotent)
do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        begin
            alter publication supabase_realtime add table public.message_reactions;
        exception when duplicate_object then null;
        end;
        begin
            alter publication supabase_realtime add table public.chat_shared_settings;
        exception when duplicate_object then null;
        end;
    end if;
end $$;
