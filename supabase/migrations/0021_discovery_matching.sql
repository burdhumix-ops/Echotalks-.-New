-- EchoTalks Phase 3B Migration 0021: Friends, Mutual Friends & Discovery Matching
-- Additive & idempotent. Preserves existing profiles, friendships, and blocks.

-- ============================================================================
-- 1. DISCOVERY PREFERENCE COLUMNS ON public.profiles
-- ============================================================================

alter table public.profiles
    add column if not exists interests text[] not null default '{}',
    add column if not exists languages text[] not null default '{}',
    add column if not exists conversation_styles text[] not null default '{}',
    add column if not exists discoverable boolean not null default true,
    add column if not exists share_interests_for_discovery boolean not null default false;

create index if not exists idx_profiles_discoverable_online
    on public.profiles (discoverable, is_online desc, last_seen_at desc)
    where visibility_public = true and is_deactivated = false;

-- ============================================================================
-- 2. DISCOVERY DISMISSALS TABLE & RLS
-- ============================================================================

create table if not exists public.discovery_dismissals (
    user_id uuid not null references public.profiles(id) on delete cascade,
    target_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, target_id),
    constraint discovery_dismissals_no_self check (user_id <> target_id)
);

create index if not exists idx_discovery_dismissals_user
    on public.discovery_dismissals (user_id, created_at desc);

alter table public.discovery_dismissals enable row level security;
revoke all on table public.discovery_dismissals from public, anon, authenticated;
grant select, insert, delete on table public.discovery_dismissals to authenticated;
grant all on table public.discovery_dismissals to service_role;

drop policy if exists "discovery_dismissals_select_own" on public.discovery_dismissals;
create policy "discovery_dismissals_select_own" on public.discovery_dismissals
    for select to authenticated
    using (user_id = auth.uid());

drop policy if exists "discovery_dismissals_insert_own" on public.discovery_dismissals;
create policy "discovery_dismissals_insert_own" on public.discovery_dismissals
    for insert to authenticated
    with check (user_id = auth.uid() and target_id <> auth.uid());

drop policy if exists "discovery_dismissals_delete_own" on public.discovery_dismissals;
create policy "discovery_dismissals_delete_own" on public.discovery_dismissals
    for delete to authenticated
    using (user_id = auth.uid());

-- ============================================================================
-- 3. SERVER-RANKED DISCOVERY CANDIDATES RPC
-- ============================================================================

create or replace function public.discover_candidates(
    p_limit integer default 30
)
returns table (
    id uuid,
    username text,
    display_name text,
    avatar_url text,
    banner_url text,
    photos text[],
    bio text,
    country text,
    country_code text,
    gender text,
    age integer,
    age_declared boolean,
    country_declared boolean,
    country_verification text,
    is_online boolean,
    last_seen_at timestamptz,
    show_online_status boolean,
    ghost_mode boolean,
    is_verified boolean,
    is_official_owner boolean,
    verification_status text,
    role text,
    audio_preview_title text,
    likes_count integer,
    account_state text,
    friend_status text,
    is_liked boolean,
    shared_interests text[],
    shared_languages text[],
    shared_conversation_styles text[],
    mutual_friends_count integer
)
language plpgsql
stable
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_limit integer := least(greatest(coalesce(p_limit, 30), 1), 100);
    v_self_share boolean := false;
    v_self_interests text[] := '{}'::text[];
    v_self_languages text[] := '{}'::text[];
    v_self_styles text[] := '{}'::text[];
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    select
        coalesce(p.share_interests_for_discovery, false),
        coalesce(p.interests, '{}'::text[]),
        coalesce(p.languages, '{}'::text[]),
        coalesce(p.conversation_styles, '{}'::text[])
      into v_self_share, v_self_interests, v_self_languages, v_self_styles
      from public.profiles p
     where p.id = v_uid;

    return query
    with my_friends as (
        select case when f.user_a = v_uid then f.user_b else f.user_a end as friend_id
          from public.friendships f
         where f.status = 'accepted'
           and (f.user_a = v_uid or f.user_b = v_uid)
    ),
    candidate_base as (
        select
            p.*,
            coalesce(f.status, 'none') as rel_status,
            exists (
                select 1
                  from public.profile_likes pl
                 where pl.liker_id = v_uid
                   and pl.liked_id = p.id
            ) as liked_by_me,
            case
                when v_self_share and coalesce(p.share_interests_for_discovery, false) then
                    coalesce(
                        array(
                            select x
                              from unnest(coalesce(p.interests, '{}'::text[])) as x
                             where x = any(v_self_interests)
                        ),
                        '{}'::text[]
                    )
                else '{}'::text[]
            end as calc_shared_interests,
            case
                when v_self_share and coalesce(p.share_interests_for_discovery, false) then
                    coalesce(
                        array(
                            select x
                              from unnest(coalesce(p.languages, '{}'::text[])) as x
                             where x = any(v_self_languages)
                        ),
                        '{}'::text[]
                    )
                else '{}'::text[]
            end as calc_shared_languages,
            case
                when v_self_share and coalesce(p.share_interests_for_discovery, false) then
                    coalesce(
                        array(
                            select x
                              from unnest(coalesce(p.conversation_styles, '{}'::text[])) as x
                             where x = any(v_self_styles)
                        ),
                        '{}'::text[]
                    )
                else '{}'::text[]
            end as calc_shared_styles,
            (
                select count(distinct mf.friend_id)::integer
                  from my_friends mf
                  join public.friendships f2
                    on f2.status = 'accepted'
                   and (
                       (f2.user_a = least(p.id, mf.friend_id) and f2.user_b = greatest(p.id, mf.friend_id))
                   )
                 where mf.friend_id <> p.id
            ) as calc_mutual_friends
        from public.profiles p
        left join public.friendships f
          on f.user_a = least(v_uid, p.id)
         and f.user_b = greatest(v_uid, p.id)
       where p.id <> v_uid
         and coalesce(p.discoverable, true) = true
         and coalesce(p.visibility_public, true) = true
         and coalesce(p.is_deactivated, false) = false
         and coalesce(p.account_state, 'active') not in ('disabled_under_review', 'permanently_blocked')
         and not public.is_blocked_between(v_uid, p.id)
         and coalesce(f.status, 'none') <> 'accepted'
         and not exists (
             select 1
               from public.discovery_dismissals dd
              where dd.user_id = v_uid
                and dd.target_id = p.id
         )
    )
    select
        cb.id,
        cb.username,
        cb.display_name,
        cb.avatar_url,
        cb.banner_url,
        cb.photos,
        cb.bio,
        cb.country,
        cb.country_code,
        cb.gender,
        cb.age,
        cb.age_declared,
        cb.country_declared,
        cb.country_verification,
        (cb.is_online and cb.show_online_status and not cb.ghost_mode) as is_online,
        case when cb.show_online_status and not cb.ghost_mode then cb.last_seen_at else null end as last_seen_at,
        cb.show_online_status,
        cb.ghost_mode,
        cb.is_verified,
        cb.is_official_owner,
        cb.verification_status,
        cb.role,
        cb.audio_preview_title,
        cb.likes_count,
        cb.account_state,
        cb.rel_status as friend_status,
        cb.liked_by_me as is_liked,
        cb.calc_shared_interests as shared_interests,
        cb.calc_shared_languages as shared_languages,
        cb.calc_shared_styles as shared_conversation_styles,
        cb.calc_mutual_friends as mutual_friends_count
    from candidate_base cb
    order by
        (
            coalesce(array_length(cb.calc_shared_interests, 1), 0) * 3
            + coalesce(array_length(cb.calc_shared_languages, 1), 0) * 2
            + coalesce(array_length(cb.calc_shared_styles, 1), 0) * 2
            + least(cb.calc_mutual_friends, 5)
        ) desc,
        (cb.is_online and cb.show_online_status and not cb.ghost_mode) desc,
        cb.last_seen_at desc nulls last,
        cb.created_at desc
    limit v_limit;
end;
$$;

revoke all on function public.discover_candidates(integer) from public, anon;
grant execute on function public.discover_candidates(integer) to authenticated;
