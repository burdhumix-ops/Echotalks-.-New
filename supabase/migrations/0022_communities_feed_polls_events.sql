-- EchoTalks Phase 3C Migration 0022: Communities, Feed, Polls & Events
-- Additive & idempotent. All client writes go through security-definer RPCs.
-- Event locations are strictly text-only (no coordinates or GPS).

-- ============================================================================
-- 1. GENERIC RATE LIMIT HELPER (INTERNAL ONLY)
-- ============================================================================

create table if not exists public.user_rate_limits (
    user_id uuid not null references public.profiles(id) on delete cascade,
    action text not null,
    attempts integer not null default 0 check (attempts >= 0),
    window_started_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, action)
);

alter table public.user_rate_limits enable row level security;
revoke all on table public.user_rate_limits from public, anon, authenticated;
grant all on table public.user_rate_limits to service_role;

create or replace function public.consume_rate_limit(
    p_action text,
    p_max integer,
    p_window_seconds integer
)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_now timestamptz := timezone('utc', now());
    v_row public.user_rate_limits%rowtype;
    v_elapsed integer;
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    insert into public.user_rate_limits (user_id, action, attempts, window_started_at, updated_at)
    values (v_uid, p_action, 0, v_now, v_now)
    on conflict (user_id, action) do nothing;

    select *
      into v_row
      from public.user_rate_limits
     where user_id = v_uid
       and action = p_action
       for update;

    v_elapsed := greatest(0, floor(extract(epoch from (v_now - v_row.window_started_at)))::integer);

    if v_elapsed >= greatest(1, p_window_seconds) then
        update public.user_rate_limits
           set attempts = 1,
               window_started_at = v_now,
               updated_at = v_now
         where user_id = v_uid
           and action = p_action;
        return true;
    end if;

    if v_row.attempts >= greatest(1, p_max) then
        raise exception 'RATE_LIMIT_EXCEEDED' using errcode = 'P0001';
    end if;

    update public.user_rate_limits
       set attempts = v_row.attempts + 1,
           updated_at = v_now
     where user_id = v_uid
       and action = p_action;

    return true;
end;
$$;

revoke all on function public.consume_rate_limit(text, integer, integer) from public, anon, authenticated;
grant execute on function public.consume_rate_limit(text, integer, integer) to service_role;

-- ============================================================================
-- 2. COMMUNITIES TABLES (9 TABLES)
-- ============================================================================

create table if not exists public.communities (
    id uuid primary key default gen_random_uuid(),
    name text not null check (char_length(trim(name)) between 3 and 80),
    description text not null default '' check (char_length(description) <= 500),
    category text not null check (
        category in (
            'photography', 'music', 'books', 'art_design', 'languages',
            'technology', 'films', 'travel', 'gaming', 'education',
            'creative_writing', 'science', 'lifestyle', 'fitness', 'food', 'general'
        )
    ),
    join_mode text not null default 'open' check (join_mode in ('open', 'approval')),
    owner_id uuid not null references public.profiles(id) on delete cascade,
    member_count integer not null default 1 check (member_count >= 0),
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_communities_category_created
    on public.communities (category, created_at desc);

create table if not exists public.community_members (
    community_id uuid not null references public.communities(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    role text not null default 'member' check (role in ('owner', 'moderator', 'member')),
    status text not null default 'active' check (status in ('active', 'pending')),
    joined_at timestamptz not null default timezone('utc', now()),
    primary key (community_id, user_id)
);

create index if not exists idx_community_members_user_status
    on public.community_members (user_id, status);

create table if not exists public.community_posts (
    id uuid primary key default gen_random_uuid(),
    community_id uuid not null references public.communities(id) on delete cascade,
    author_id uuid not null references public.profiles(id) on delete cascade,
    body text not null default '' check (char_length(body) <= 4000),
    media_path text,
    has_poll boolean not null default false,
    comment_count integer not null default 0 check (comment_count >= 0),
    created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_community_posts_comm_created
    on public.community_posts (community_id, created_at desc);

create table if not exists public.community_comments (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.community_posts(id) on delete cascade,
    community_id uuid not null references public.communities(id) on delete cascade,
    author_id uuid not null references public.profiles(id) on delete cascade,
    body text not null check (char_length(trim(body)) between 1 and 2000),
    created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_community_comments_post_created
    on public.community_comments (post_id, created_at asc);

create table if not exists public.community_polls (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null unique references public.community_posts(id) on delete cascade,
    question text not null check (char_length(trim(question)) between 1 and 240),
    closes_at timestamptz,
    created_at timestamptz not null default timezone('utc', now())
);

create table if not exists public.community_poll_options (
    id uuid primary key default gen_random_uuid(),
    poll_id uuid not null references public.community_polls(id) on delete cascade,
    option_index integer not null check (option_index >= 0 and option_index < 6),
    label text not null check (char_length(trim(label)) between 1 and 100),
    vote_count integer not null default 0 check (vote_count >= 0),
    unique (poll_id, option_index)
);

create table if not exists public.community_poll_votes (
    poll_id uuid not null references public.community_polls(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    option_id uuid not null references public.community_poll_options(id) on delete cascade,
    created_at timestamptz not null default timezone('utc', now()),
    primary key (poll_id, user_id)
);

create table if not exists public.community_events (
    id uuid primary key default gen_random_uuid(),
    community_id uuid not null references public.communities(id) on delete cascade,
    creator_id uuid not null references public.profiles(id) on delete cascade,
    title text not null check (char_length(trim(title)) between 1 and 140),
    description text not null default '' check (char_length(description) <= 1000),
    starts_at timestamptz not null,
    event_timezone text not null default 'UTC' check (char_length(trim(event_timezone)) between 1 and 64),
    location_text text not null default '' check (char_length(location_text) <= 200),
    going_count integer not null default 0 check (going_count >= 0),
    interested_count integer not null default 0 check (interested_count >= 0),
    created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_community_events_comm_starts
    on public.community_events (community_id, starts_at asc);

create table if not exists public.community_event_rsvps (
    event_id uuid not null references public.community_events(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    status text not null check (status in ('going', 'interested', 'not_going')),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (event_id, user_id)
);

-- ============================================================================
-- 3. SECURITY HELPERS & STRICT RLS (READ-ONLY FOR AUTHENTICATED; WRITES RPC-ONLY)
-- ============================================================================

create or replace function public.is_community_member(
    p_community_id uuid,
    p_user_id uuid default auth.uid()
)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1
          from public.community_members cm
         where cm.community_id = p_community_id
           and cm.user_id = p_user_id
           and cm.status = 'active'
    );
$$;

revoke all on function public.is_community_member(uuid, uuid) from public, anon;
grant execute on function public.is_community_member(uuid, uuid) to authenticated, service_role;

create or replace function public.require_active_account()
returns uuid
language plpgsql
stable
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_state text := 'active';
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    select coalesce(account_state, 'active')
      into v_state
      from public.profiles
     where id = v_uid;

    if coalesce(v_state, 'active') in ('disabled_under_review', 'permanently_blocked') then
        raise exception 'Account is restricted' using errcode = '42501';
    end if;

    return v_uid;
end;
$$;

revoke all on function public.require_active_account() from public, anon;
grant execute on function public.require_active_account() to authenticated, service_role;

do $$
declare
    t text;
    tbls text[] := array[
        'communities', 'community_members', 'community_posts',
        'community_comments', 'community_polls', 'community_poll_options',
        'community_poll_votes', 'community_events', 'community_event_rsvps'
    ];
begin
    foreach t in array tbls loop
        execute format('alter table public.%I enable row level security', t);
        execute format('revoke all on table public.%I from public, anon, authenticated', t);
        execute format('grant select on table public.%I to authenticated', t);
        execute format('grant all on table public.%I to service_role', t);
    end loop;
end $$;

drop policy if exists "communities_select_all" on public.communities;
create policy "communities_select_all" on public.communities
    for select to authenticated
    using (true);

drop policy if exists "community_members_select_member_or_self" on public.community_members;
create policy "community_members_select_member_or_self" on public.community_members
    for select to authenticated
    using (user_id = auth.uid() or public.is_community_member(community_id, auth.uid()));

drop policy if exists "community_posts_select_member" on public.community_posts;
create policy "community_posts_select_member" on public.community_posts
    for select to authenticated
    using (public.is_community_member(community_id, auth.uid()));

drop policy if exists "community_comments_select_member" on public.community_comments;
create policy "community_comments_select_member" on public.community_comments
    for select to authenticated
    using (public.is_community_member(community_id, auth.uid()));

drop policy if exists "community_polls_select_member" on public.community_polls;
create policy "community_polls_select_member" on public.community_polls
    for select to authenticated
    using (
        exists (
            select 1 from public.community_posts cp
             where cp.id = community_polls.post_id
               and public.is_community_member(cp.community_id, auth.uid())
        )
    );

drop policy if exists "community_poll_options_select_member" on public.community_poll_options;
create policy "community_poll_options_select_member" on public.community_poll_options
    for select to authenticated
    using (
        exists (
            select 1
              from public.community_polls pl
              join public.community_posts cp on cp.id = pl.post_id
             where pl.id = community_poll_options.poll_id
               and public.is_community_member(cp.community_id, auth.uid())
        )
    );

drop policy if exists "community_poll_votes_select_own" on public.community_poll_votes;
create policy "community_poll_votes_select_own" on public.community_poll_votes
    for select to authenticated
    using (user_id = auth.uid());

drop policy if exists "community_events_select_member" on public.community_events;
create policy "community_events_select_member" on public.community_events
    for select to authenticated
    using (public.is_community_member(community_id, auth.uid()));

drop policy if exists "community_event_rsvps_select_own" on public.community_event_rsvps;
create policy "community_event_rsvps_select_own" on public.community_event_rsvps
    for select to authenticated
    using (user_id = auth.uid());

-- ============================================================================
-- 4. RPC WRITE FUNCTIONS
-- ============================================================================

create or replace function public.create_community(
    p_name text,
    p_description text default '',
    p_category text default 'general',
    p_join_mode text default 'open'
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_name text := trim(coalesce(p_name, ''));
    v_desc text := trim(coalesce(p_description, ''));
    v_cat text := lower(trim(coalesce(p_category, 'general')));
    v_mode text := lower(trim(coalesce(p_join_mode, 'open')));
    v_comm_id uuid;
begin
    perform public.consume_rate_limit('create_community', 5, 3600);

    if char_length(v_name) < 3 or char_length(v_name) > 80 then
        raise exception 'Community name must be between 3 and 80 characters' using errcode = '22023';
    end if;
    if char_length(v_desc) > 500 then
        raise exception 'Description cannot exceed 500 characters' using errcode = '22023';
    end if;
    if v_cat not in (
        'photography', 'music', 'books', 'art_design', 'languages',
        'technology', 'films', 'travel', 'gaming', 'education',
        'creative_writing', 'science', 'lifestyle', 'fitness', 'food', 'general'
    ) then
        raise exception 'Invalid community category' using errcode = '22023';
    end if;
    if v_mode not in ('open', 'approval') then
        raise exception 'Invalid join mode' using errcode = '22023';
    end if;

    insert into public.communities (name, description, category, join_mode, owner_id, member_count)
    values (v_name, v_desc, v_cat, v_mode, v_uid, 1)
    returning id into v_comm_id;

    insert into public.community_members (community_id, user_id, role, status)
    values (v_comm_id, v_uid, 'owner', 'active');

    return v_comm_id;
end;
$$;

revoke all on function public.create_community(text, text, text, text) from public, anon;
grant execute on function public.create_community(text, text, text, text) to authenticated;

create or replace function public.request_join(p_community_id uuid)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_comm public.communities%rowtype;
    v_existing public.community_members%rowtype;
    v_next_status text;
begin
    perform public.consume_rate_limit('request_join', 20, 600);

    select *
      into v_comm
      from public.communities
     where id = p_community_id
     for update;

    if not found then
        raise exception 'Community not found' using errcode = 'P0002';
    end if;

    select *
      into v_existing
      from public.community_members
     where community_id = p_community_id
       and user_id = v_uid;

    if found and v_existing.status = 'active' then
        return 'active';
    end if;

    v_next_status := case when v_comm.join_mode = 'open' then 'active' else 'pending' end;

    insert into public.community_members (community_id, user_id, role, status)
    values (p_community_id, v_uid, 'member', v_next_status)
    on conflict (community_id, user_id) do update
       set status = excluded.status;

    if v_next_status = 'active' then
        update public.communities
           set member_count = (
               select count(*)::integer
                 from public.community_members
                where community_id = p_community_id
                  and status = 'active'
           ),
               updated_at = timezone('utc', now())
         where id = p_community_id;
    end if;

    return v_next_status;
end;
$$;

revoke all on function public.request_join(uuid) from public, anon;
grant execute on function public.request_join(uuid) to authenticated;

create or replace function public.leave_community(p_community_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_member public.community_members%rowtype;
begin
    select *
      into v_member
      from public.community_members
     where community_id = p_community_id
       and user_id = v_uid;

    if not found then
        return;
    end if;

    if v_member.role = 'owner' then
        raise exception 'OWNER_MUST_TRANSFER_BEFORE_LEAVING' using errcode = 'P0001';
    end if;

    delete from public.community_members
     where community_id = p_community_id
       and user_id = v_uid;

    update public.communities
       set member_count = (
           select count(*)::integer
             from public.community_members
            where community_id = p_community_id
              and status = 'active'
       ),
           updated_at = timezone('utc', now())
     where id = p_community_id;
end;
$$;

revoke all on function public.leave_community(uuid) from public, anon;
grant execute on function public.leave_community(uuid) to authenticated;

create or replace function public.approve_community_member(
    p_community_id uuid,
    p_target_user_id uuid,
    p_approve boolean
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_actor_role text;
begin
    select role
      into v_actor_role
      from public.community_members
     where community_id = p_community_id
       and user_id = v_uid
       and status = 'active';

    if v_actor_role not in ('owner', 'moderator') then
        raise exception 'Only owners or moderators can manage requests' using errcode = '42501';
    end if;

    if p_approve then
        update public.community_members
           set status = 'active'
         where community_id = p_community_id
           and user_id = p_target_user_id
           and status = 'pending';
    else
        delete from public.community_members
         where community_id = p_community_id
           and user_id = p_target_user_id
           and status = 'pending';
    end if;

    update public.communities
       set member_count = (
           select count(*)::integer
             from public.community_members
            where community_id = p_community_id
              and status = 'active'
       ),
           updated_at = timezone('utc', now())
     where id = p_community_id;
end;
$$;

revoke all on function public.approve_community_member(uuid, uuid, boolean) from public, anon;
grant execute on function public.approve_community_member(uuid, uuid, boolean) to authenticated;

create or replace function public.transfer_community_ownership(
    p_community_id uuid,
    p_new_owner_id uuid
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_owner_id uuid;
begin
    select owner_id
      into v_owner_id
      from public.communities
     where id = p_community_id
     for update;

    if v_owner_id is distinct from v_uid then
        raise exception 'Only the current owner can transfer ownership' using errcode = '42501';
    end if;
    if p_new_owner_id is null or p_new_owner_id = v_uid then
        raise exception 'Choose another active member' using errcode = '22023';
    end if;
    if not public.is_community_member(p_community_id, p_new_owner_id) then
        raise exception 'Target user must be an active member' using errcode = '22023';
    end if;

    update public.community_members
       set role = 'member'
     where community_id = p_community_id
       and user_id = v_uid;

    update public.community_members
       set role = 'owner'
     where community_id = p_community_id
       and user_id = p_new_owner_id;

    update public.communities
       set owner_id = p_new_owner_id,
           updated_at = timezone('utc', now())
     where id = p_community_id;
end;
$$;

revoke all on function public.transfer_community_ownership(uuid, uuid) from public, anon;
grant execute on function public.transfer_community_ownership(uuid, uuid) to authenticated;

create or replace function public.create_post(
    p_community_id uuid,
    p_body text default '',
    p_media_path text default null,
    p_poll_question text default null,
    p_poll_options text[] default null,
    p_poll_closes_at timestamptz default null
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_body text := trim(coalesce(p_body, ''));
    v_media text := nullif(trim(coalesce(p_media_path, '')), '');
    v_question text := nullif(trim(coalesce(p_poll_question, '')), '');
    v_clean_options text[] := '{}'::text[];
    v_opt text;
    v_post_id uuid;
    v_poll_id uuid;
    v_idx integer := 0;
begin
    perform public.consume_rate_limit('create_post', 20, 600);

    if not public.is_community_member(p_community_id, v_uid) then
        raise exception 'Join this community before posting' using errcode = '42501';
    end if;

    if char_length(v_body) > 4000 then
        raise exception 'Post text cannot exceed 4000 characters' using errcode = '22023';
    end if;

    if v_question is not null then
        if char_length(v_question) > 240 then
            raise exception 'Poll question cannot exceed 240 characters' using errcode = '22023';
        end if;
        if p_poll_options is not null then
            foreach v_opt in array p_poll_options loop
                v_opt := trim(coalesce(v_opt, ''));
                if char_length(v_opt) between 1 and 100 then
                    v_clean_options := array_append(v_clean_options, v_opt);
                end if;
            end loop;
        end if;
        if coalesce(array_length(v_clean_options, 1), 0) < 2 or array_length(v_clean_options, 1) > 6 then
            raise exception 'Polls require between 2 and 6 options' using errcode = '22023';
        end if;
    end if;

    if char_length(v_body) = 0 and v_media is null and v_question is null then
        raise exception 'Post cannot be empty' using errcode = '22023';
    end if;

    insert into public.community_posts (community_id, author_id, body, media_path, has_poll)
    values (p_community_id, v_uid, v_body, v_media, v_question is not null)
    returning id into v_post_id;

    if v_question is not null then
        insert into public.community_polls (post_id, question, closes_at)
        values (v_post_id, v_question, p_poll_closes_at)
        returning id into v_poll_id;

        foreach v_opt in array v_clean_options loop
            insert into public.community_poll_options (poll_id, option_index, label)
            values (v_poll_id, v_idx, v_opt);
            v_idx := v_idx + 1;
        end loop;
    end if;

    return v_post_id;
end;
$$;

revoke all on function public.create_post(uuid, text, text, text, text[], timestamptz) from public, anon;
grant execute on function public.create_post(uuid, text, text, text, text[], timestamptz) to authenticated;

create or replace function public.add_comment(
    p_post_id uuid,
    p_body text
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_clean text := trim(coalesce(p_body, ''));
    v_comm_id uuid;
    v_comment_id uuid;
begin
    perform public.consume_rate_limit('add_comment', 40, 600);

    if char_length(v_clean) < 1 or char_length(v_clean) > 2000 then
        raise exception 'Comment must be between 1 and 2000 characters' using errcode = '22023';
    end if;

    select community_id
      into v_comm_id
      from public.community_posts
     where id = p_post_id;

    if v_comm_id is null then
        raise exception 'Post not found' using errcode = 'P0002';
    end if;

    if not public.is_community_member(v_comm_id, v_uid) then
        raise exception 'Join this community to comment' using errcode = '42501';
    end if;

    insert into public.community_comments (post_id, community_id, author_id, body)
    values (p_post_id, v_comm_id, v_uid, v_clean)
    returning id into v_comment_id;

    update public.community_posts
       set comment_count = comment_count + 1
     where id = p_post_id;

    return v_comment_id;
end;
$$;

revoke all on function public.add_comment(uuid, text) from public, anon;
grant execute on function public.add_comment(uuid, text) to authenticated;

create or replace function public.vote_poll(
    p_poll_id uuid,
    p_option_id uuid
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_comm_id uuid;
    v_closes_at timestamptz;
    v_prev_option_id uuid;
begin
    perform public.consume_rate_limit('vote_poll', 60, 600);

    select cp.community_id, pl.closes_at
      into v_comm_id, v_closes_at
      from public.community_polls pl
      join public.community_posts cp on cp.id = pl.post_id
     where pl.id = p_poll_id;

    if v_comm_id is null then
        raise exception 'Poll not found' using errcode = 'P0002';
    end if;
    if not public.is_community_member(v_comm_id, v_uid) then
        raise exception 'Join this community to vote' using errcode = '42501';
    end if;
    if v_closes_at is not null and v_closes_at <= timezone('utc', now()) then
        raise exception 'This poll has closed' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.community_poll_options
         where id = p_option_id and poll_id = p_poll_id
    ) then
        raise exception 'Invalid poll option' using errcode = '22023';
    end if;

    select option_id
      into v_prev_option_id
      from public.community_poll_votes
     where poll_id = p_poll_id
       and user_id = v_uid
       for update;

    if v_prev_option_id = p_option_id then
        return;
    end if;

    if v_prev_option_id is not null then
        update public.community_poll_options
           set vote_count = greatest(0, vote_count - 1)
         where id = v_prev_option_id;

        update public.community_poll_votes
           set option_id = p_option_id,
               created_at = timezone('utc', now())
         where poll_id = p_poll_id
           and user_id = v_uid;
    else
        insert into public.community_poll_votes (poll_id, user_id, option_id)
        values (p_poll_id, v_uid, p_option_id);
    end if;

    update public.community_poll_options
       set vote_count = vote_count + 1
     where id = p_option_id;
end;
$$;

revoke all on function public.vote_poll(uuid, uuid) from public, anon;
grant execute on function public.vote_poll(uuid, uuid) to authenticated;

create or replace function public.create_event(
    p_community_id uuid,
    p_title text,
    p_description text default '',
    p_starts_at timestamptz default null,
    p_event_timezone text default 'UTC',
    p_location_text text default ''
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_title text := trim(coalesce(p_title, ''));
    v_desc text := trim(coalesce(p_description, ''));
    v_tz text := trim(coalesce(p_event_timezone, 'UTC'));
    v_loc text := trim(coalesce(p_location_text, ''));
    v_event_id uuid;
begin
    perform public.consume_rate_limit('create_event', 10, 3600);

    if not public.is_community_member(p_community_id, v_uid) then
        raise exception 'Join this community before creating events' using errcode = '42501';
    end if;
    if char_length(v_title) < 1 or char_length(v_title) > 140 then
        raise exception 'Event title must be between 1 and 140 characters' using errcode = '22023';
    end if;
    if char_length(v_desc) > 1000 then
        raise exception 'Event description cannot exceed 1000 characters' using errcode = '22023';
    end if;
    if p_starts_at is null then
        raise exception 'Event start time is required' using errcode = '22023';
    end if;
    if char_length(v_tz) < 1 or char_length(v_tz) > 64 then
        raise exception 'Invalid event timezone' using errcode = '22023';
    end if;
    if char_length(v_loc) > 200 then
        raise exception 'Location text cannot exceed 200 characters' using errcode = '22023';
    end if;

    insert into public.community_events (
        community_id, creator_id, title, description, starts_at, event_timezone, location_text
    )
    values (p_community_id, v_uid, v_title, v_desc, p_starts_at, v_tz, v_loc)
    returning id into v_event_id;

    return v_event_id;
end;
$$;

revoke all on function public.create_event(uuid, text, text, timestamptz, text, text) from public, anon;
grant execute on function public.create_event(uuid, text, text, timestamptz, text, text) to authenticated;

create or replace function public.set_rsvp(
    p_event_id uuid,
    p_status text
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := public.require_active_account();
    v_comm_id uuid;
    v_status text := lower(trim(coalesce(p_status, '')));
begin
    perform public.consume_rate_limit('set_rsvp', 60, 600);

    if v_status not in ('going', 'interested', 'not_going') then
        raise exception 'Invalid RSVP status' using errcode = '22023';
    end if;

    select community_id
      into v_comm_id
      from public.community_events
     where id = p_event_id;

    if v_comm_id is null then
        raise exception 'Event not found' using errcode = 'P0002';
    end if;
    if not public.is_community_member(v_comm_id, v_uid) then
        raise exception 'Join this community to RSVP' using errcode = '42501';
    end if;

    insert into public.community_event_rsvps (event_id, user_id, status, updated_at)
    values (p_event_id, v_uid, v_status, timezone('utc', now()))
    on conflict (event_id, user_id) do update
       set status = excluded.status,
           updated_at = timezone('utc', now());

    update public.community_events
       set going_count = (
               select count(*)::integer from public.community_event_rsvps
                where event_id = p_event_id and status = 'going'
           ),
           interested_count = (
               select count(*)::integer from public.community_event_rsvps
                where event_id = p_event_id and status = 'interested'
           )
     where id = p_event_id;
end;
$$;

revoke all on function public.set_rsvp(uuid, text) from public, anon;
grant execute on function public.set_rsvp(uuid, text) to authenticated;

-- ============================================================================
-- 5. PRIVATE STORAGE BUCKET community-media & POLICIES
-- ============================================================================

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'community-media',
    'community-media',
    false,
    5242880,
    array['image/jpeg', 'image/png', 'image/webp']
)
on conflict (id) do update
set public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "community_media_member_read" on storage.objects;
create policy "community_media_member_read" on storage.objects
    for select to authenticated
    using (
        bucket_id = 'community-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F-]{36}$'
        and public.is_community_member(((storage.foldername(name))[1])::uuid, auth.uid())
    );

drop policy if exists "community_media_member_upload" on storage.objects;
create policy "community_media_member_upload" on storage.objects
    for insert to authenticated
    with check (
        bucket_id = 'community-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F-]{36}$'
        and (storage.foldername(name))[2] = auth.uid()::text
        and public.is_community_member(((storage.foldername(name))[1])::uuid, auth.uid())
    );

drop policy if exists "community_media_owner_delete" on storage.objects;
create policy "community_media_owner_delete" on storage.objects
    for delete to authenticated
    using (
        bucket_id = 'community-media'
        and (storage.foldername(name))[2] = auth.uid()::text
    );
