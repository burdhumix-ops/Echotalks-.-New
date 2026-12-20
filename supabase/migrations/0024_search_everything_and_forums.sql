-- EchoTalks Migration 0024: Unified Search & Community Forums Schema
-- Additive & idempotent. Closes missing 0013..0018 slots for search_everything RPC,
-- forum_topics, forum_replies, forum_topic_votes, moments, and moment_reactions.

-- ============================================================================
-- 1. FORUM TOPICS, REPLIES, AND TOPIC VOTES
-- ============================================================================

create table if not exists public.forum_topics (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references public.profiles(id) on delete cascade,
    category text not null default 'general',
    title text not null,
    body text not null,
    reply_count integer not null default 0 check (reply_count >= 0),
    upvote_count integer not null default 0 check (upvote_count >= 0),
    is_pinned boolean not null default false,
    is_locked boolean not null default false,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_forum_topics_category_created
    on public.forum_topics (category, is_pinned desc, created_at desc);

create index if not exists idx_forum_topics_author
    on public.forum_topics (author_id);

alter table public.forum_topics enable row level security;
revoke all on table public.forum_topics from public;
grant select on table public.forum_topics to authenticated, anon;
grant insert, update, delete on table public.forum_topics to authenticated;
grant all on table public.forum_topics to service_role;

drop policy if exists "forum_topics_select_all" on public.forum_topics;
create policy "forum_topics_select_all" on public.forum_topics
    for select to authenticated, anon
    using (true);

drop policy if exists "forum_topics_insert_own" on public.forum_topics;
create policy "forum_topics_insert_own" on public.forum_topics
    for insert to authenticated
    with check (author_id = auth.uid());

drop policy if exists "forum_topics_update_own" on public.forum_topics;
create policy "forum_topics_update_own" on public.forum_topics
    for update to authenticated
    using (author_id = auth.uid() or public.is_admin_or_owner());

drop policy if exists "forum_topics_delete_own" on public.forum_topics;
create policy "forum_topics_delete_own" on public.forum_topics
    for delete to authenticated
    using (author_id = auth.uid() or public.is_admin_or_owner());

-- Forum Replies
create table if not exists public.forum_replies (
    id uuid primary key default gen_random_uuid(),
    topic_id uuid not null references public.forum_topics(id) on delete cascade,
    author_id uuid not null references public.profiles(id) on delete cascade,
    body text not null,
    created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_forum_replies_topic_created
    on public.forum_replies (topic_id, created_at asc);

alter table public.forum_replies enable row level security;
revoke all on table public.forum_replies from public;
grant select on table public.forum_replies to authenticated, anon;
grant insert, delete on table public.forum_replies to authenticated;
grant all on table public.forum_replies to service_role;

drop policy if exists "forum_replies_select_all" on public.forum_replies;
create policy "forum_replies_select_all" on public.forum_replies
    for select to authenticated, anon
    using (true);

drop policy if exists "forum_replies_insert_own" on public.forum_replies;
create policy "forum_replies_insert_own" on public.forum_replies
    for insert to authenticated
    with check (author_id = auth.uid());

drop policy if exists "forum_replies_delete_own" on public.forum_replies;
create policy "forum_replies_delete_own" on public.forum_replies
    for delete to authenticated
    using (author_id = auth.uid() or public.is_admin_or_owner());

-- Forum Topic Votes
create table if not exists public.forum_topic_votes (
    topic_id uuid not null references public.forum_topics(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default timezone('utc', now()),
    primary key (topic_id, user_id)
);

alter table public.forum_topic_votes enable row level security;
revoke all on table public.forum_topic_votes from public;
grant select, insert, delete on table public.forum_topic_votes to authenticated;
grant all on table public.forum_topic_votes to service_role;

drop policy if exists "forum_topic_votes_select" on public.forum_topic_votes;
create policy "forum_topic_votes_select" on public.forum_topic_votes
    for select to authenticated
    using (true);

drop policy if exists "forum_topic_votes_insert_own" on public.forum_topic_votes;
create policy "forum_topic_votes_insert_own" on public.forum_topic_votes
    for insert to authenticated
    with check (user_id = auth.uid());

drop policy if exists "forum_topic_votes_delete_own" on public.forum_topic_votes;
create policy "forum_topic_votes_delete_own" on public.forum_topic_votes
    for delete to authenticated
    using (user_id = auth.uid());

-- Trigger to maintain topic reply count
create or replace function public.update_forum_reply_count()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if tg_op = 'INSERT' then
        update public.forum_topics
           set reply_count = reply_count + 1,
               updated_at = timezone('utc', now())
         where id = new.topic_id;
        return new;
    elsif tg_op = 'DELETE' then
        update public.forum_topics
           set reply_count = greatest(0, reply_count - 1),
               updated_at = timezone('utc', now())
         where id = old.topic_id;
        return old;
    end if;
    return null;
end;
$$;

drop trigger if exists trg_forum_replies_count on public.forum_replies;
create trigger trg_forum_replies_count
    after insert or delete on public.forum_replies
    for each row execute function public.update_forum_reply_count();

-- Trigger to maintain topic upvote count
create or replace function public.update_forum_upvote_count()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if tg_op = 'INSERT' then
        update public.forum_topics
           set upvote_count = upvote_count + 1
         where id = new.topic_id;
        return new;
    elsif tg_op = 'DELETE' then
        update public.forum_topics
           set upvote_count = greatest(0, upvote_count - 1)
         where id = old.topic_id;
        return old;
    end if;
    return null;
end;
$$;

drop trigger if exists trg_forum_topic_votes_count on public.forum_topic_votes;
create trigger trg_forum_topic_votes_count
    after insert or delete on public.forum_topic_votes
    for each row execute function public.update_forum_upvote_count();

-- ============================================================================
-- 2. MOMENTS & MOMENT REACTIONS
-- ============================================================================

create table if not exists public.moments (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references public.profiles(id) on delete cascade,
    body text not null default '',
    media_path text,
    visibility text not null default 'everyone' check (visibility in ('everyone', 'friends', 'only_me')),
    archived boolean not null default false,
    created_at timestamptz not null default timezone('utc', now()),
    expires_at timestamptz not null default (timezone('utc', now()) + interval '24 hours')
);

create index if not exists idx_moments_author_created
    on public.moments (author_id, created_at desc);

create index if not exists idx_moments_expires
    on public.moments (expires_at)
    where archived = false;

alter table public.moments enable row level security;
revoke all on table public.moments from public;
grant select, insert, update, delete on table public.moments to authenticated;
grant all on table public.moments to service_role;

drop policy if exists "moments_select_visible" on public.moments;
create policy "moments_select_visible" on public.moments
    for select to authenticated
    using (
        author_id = auth.uid()
        or (
            archived = false
            and expires_at > timezone('utc', now())
            and (
                visibility = 'everyone'
                or (
                    visibility = 'friends'
                    and exists (
                        select 1 from public.friendships
                        where (user_a = auth.uid() and user_b = moments.author_id)
                           or (user_b = auth.uid() and user_a = moments.author_id)
                    )
                )
            )
        )
    );

drop policy if exists "moments_insert_own" on public.moments;
create policy "moments_insert_own" on public.moments
    for insert to authenticated
    with check (author_id = auth.uid());

drop policy if exists "moments_update_own" on public.moments;
create policy "moments_update_own" on public.moments
    for update to authenticated
    using (author_id = auth.uid());

drop policy if exists "moments_delete_own" on public.moments;
create policy "moments_delete_own" on public.moments
    for delete to authenticated
    using (author_id = auth.uid() or public.is_admin_or_owner());

create table if not exists public.moment_reactions (
    id uuid primary key default gen_random_uuid(),
    moment_id uuid not null references public.moments(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    kind text not null check (kind in ('like', 'laugh', 'wow', 'heart')),
    created_at timestamptz not null default timezone('utc', now()),
    unique (moment_id, user_id)
);

alter table public.moment_reactions enable row level security;
revoke all on table public.moment_reactions from public;
grant select, insert, update, delete on table public.moment_reactions to authenticated;
grant all on table public.moment_reactions to service_role;

drop policy if exists "moment_reactions_select" on public.moment_reactions;
create policy "moment_reactions_select" on public.moment_reactions
    for select to authenticated
    using (true);

drop policy if exists "moment_reactions_manage_own" on public.moment_reactions;
create policy "moment_reactions_manage_own" on public.moment_reactions
    for all to authenticated
    using (user_id = auth.uid())
    with check (user_id = auth.uid());

-- ============================================================================
-- 3. UNIFIED SEARCH RPC: search_everything
-- ============================================================================

create or replace function public.search_everything(
    p_query text,
    p_limit integer default 30
)
returns table (
    kind text,
    ref text,
    title text,
    subtitle text,
    rank double precision
)
language plpgsql
security definer
set search_path = public
as $$
declare
    v_clean text := lower(trim(coalesce(p_query, '')));
    v_pat text := '%' || v_clean || '%';
    v_uid uuid := auth.uid();
    v_lim integer := least(greatest(coalesce(p_limit, 30), 1), 60);
begin
    if char_length(v_clean) < 2 then
        return;
    end if;

    return query
    with combined as (
        -- 1. Profiles / People
        select 'person'::text as kind,
               p.id::text as ref,
               coalesce(nullif(p.display_name, ''), p.username, 'Member')::text as title,
               coalesce(nullif(p.username, ''), p.bio, '')::text as subtitle,
               case when lower(p.username) = v_clean then 1.0
                    when lower(p.username) like v_clean || '%' then 0.95
                    else 0.85
               end::double precision as rank
          from public.profiles p
         where coalesce(p.account_state, 'active') = 'active'
           and p.is_deactivated = false
           and (
               lower(coalesce(p.username, '')) like v_pat
               or lower(coalesce(p.display_name, '')) like v_pat
               or lower(coalesce(p.bio, '')) like v_pat
           )
         limit v_lim

        union all

        -- 2. Forum Topics / Discussions
        select 'topic'::text as kind,
               t.id::text as ref,
               t.title::text as title,
               substring(t.body from 1 for 120)::text as subtitle,
               0.80::double precision as rank
          from public.forum_topics t
         where lower(t.title) like v_pat
            or lower(t.body) like v_pat
         limit v_lim

        union all

        -- 3. Communities
        select 'community'::text as kind,
               c.id::text as ref,
               c.name::text as title,
               coalesce(substring(c.description from 1 for 120), '')::text as subtitle,
               0.78::double precision as rank
          from public.communities c
         where lower(c.name) like v_pat
            or lower(coalesce(c.description, '')) like v_pat
         limit v_lim

        union all

        -- 4. Voice Rooms
        select 'room'::text as kind,
               r.id::text as ref,
               r.name::text as title,
               coalesce(r.topic, 'Open Voice Room')::text as subtitle,
               0.75::double precision as rank
          from public.rooms r
         where r.is_active = true
           and (
               lower(r.name) like v_pat
               or lower(coalesce(r.topic, '')) like v_pat
           )
         limit v_lim

        union all

        -- 5. Moments
        select 'moment'::text as kind,
               m.id::text as ref,
               substring(m.body from 1 for 100)::text as title,
               'Moment'::text as subtitle,
               0.70::double precision as rank
          from public.moments m
         where m.archived = false
           and m.expires_at > timezone('utc', now())
           and (m.visibility = 'everyone' or m.author_id = v_uid)
           and lower(m.body) like v_pat
         limit v_lim
    )
    select c.kind, c.ref, c.title, c.subtitle, c.rank
      from combined c
     order by c.rank desc, c.title asc
     limit v_lim;
end;
$$;

revoke all on function public.search_everything(text, integer) from public, anon;
grant execute on function public.search_everything(text, integer) to authenticated;

-- ============================================================================
-- 4. MOMENT RPCs (MOMENT_CREATE, MOMENT_REACT, MOMENT_REPLY, ETC.)
-- ============================================================================

create or replace function public.moment_create(
    p_body text,
    p_media_path text default null,
    p_visibility text default 'everyone'
)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_clean_body text := trim(coalesce(p_body, ''));
    v_vis text := coalesce(nullif(p_visibility, ''), 'everyone');
    v_new_id uuid;
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    if char_length(v_clean_body) > 280 then
        raise exception 'Moment text cannot exceed 280 characters' using errcode = '22023';
    end if;

    if v_vis not in ('everyone', 'friends', 'only_me') then
        v_vis := 'everyone';
    end if;

    insert into public.moments (author_id, body, media_path, visibility)
    values (v_uid, v_clean_body, p_media_path, v_vis)
    returning id into v_new_id;

    return v_new_id::text;
end;
$$;

revoke all on function public.moment_create(text, text, text) from public, anon;
grant execute on function public.moment_create(text, text, text) to authenticated;

create or replace function public.moment_react(
    p_moment uuid,
    p_kind text
)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_clean_kind text := lower(trim(coalesce(p_kind, '')));
    v_existing text;
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    if v_clean_kind not in ('like', 'laugh', 'wow', 'heart') then
        raise exception 'Invalid reaction kind' using errcode = '22023';
    end if;

    select kind into v_existing
      from public.moment_reactions
     where moment_id = p_moment
       and user_id = v_uid;

    if found and v_existing = v_clean_kind then
        delete from public.moment_reactions
         where moment_id = p_moment
           and user_id = v_uid;
        return null;
    else
        insert into public.moment_reactions (moment_id, user_id, kind)
        values (p_moment, v_uid, v_clean_kind)
        on conflict (moment_id, user_id) do update
            set kind = excluded.kind,
                created_at = timezone('utc', now());
        return v_clean_kind;
    end if;
end;
$$;

revoke all on function public.moment_react(uuid, text) from public, anon;
grant execute on function public.moment_react(uuid, text) to authenticated;
