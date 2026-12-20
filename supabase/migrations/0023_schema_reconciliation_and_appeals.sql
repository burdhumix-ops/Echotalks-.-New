-- EchoTalks Migration 0023: Schema Reconciliation, Grants & Safety Vault Appeals RPCs
-- Additive & idempotent. Closes gaps from missing 0013..0018 slots, 0002 vs 0021
-- column grants, 0008 search_path hygiene, and deferred 0020 Safety Vault appeals queue.

-- ============================================================================
-- 1. RECONCILE IDENTITY COLUMNS & TABLES REFERENCED BY 0019 / 0021
-- ============================================================================

alter table public.profiles
    add column if not exists age_declared boolean not null default false,
    add column if not exists country_declared boolean not null default false,
    add column if not exists country_verification text not null default 'none',
    add column if not exists country_verified_at timestamptz;

alter table public.profiles
    drop constraint if exists profiles_country_verification_check;

alter table public.profiles
    add constraint profiles_country_verification_check check (
        country_verification in ('none', 'self_declared', 'ip_matched', 'id_verified')
    );

create table if not exists public.profile_identity_limits (
    user_id uuid primary key references public.profiles(id) on delete cascade,
    age_set_at timestamptz,
    age_change_count integer not null default 0 check (age_change_count >= 0),
    age_changed_at timestamptz,
    country_set_at timestamptz,
    country_change_count integer not null default 0 check (country_change_count >= 0),
    country_changed_at timestamptz,
    updated_at timestamptz not null default timezone('utc', now())
);

alter table public.profile_identity_limits enable row level security;
revoke all on table public.profile_identity_limits from public, anon, authenticated;
grant select on table public.profile_identity_limits to authenticated;
grant all on table public.profile_identity_limits to service_role;

drop policy if exists "profile_identity_limits_select_own" on public.profile_identity_limits;
create policy "profile_identity_limits_select_own" on public.profile_identity_limits
    for select to authenticated
    using (user_id = auth.uid());

create table if not exists public.profile_identity_changes (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    field text not null check (field in ('age', 'country')),
    old_value text,
    new_value text,
    by_privileged boolean not null default false,
    created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_profile_identity_changes_user_created
    on public.profile_identity_changes (user_id, created_at desc);

alter table public.profile_identity_changes enable row level security;
revoke all on table public.profile_identity_changes from public, anon, authenticated;
grant select on table public.profile_identity_changes to authenticated;
grant all on table public.profile_identity_changes to service_role;

drop policy if exists "profile_identity_changes_select_own" on public.profile_identity_changes;
create policy "profile_identity_changes_select_own" on public.profile_identity_changes
    for select to authenticated
    using (user_id = auth.uid());

-- Attach the identity change limit trigger idempotently (function defined in 0019)
do $$
begin
    if to_regprocedure('public.enforce_identity_change_limits()') is not null then
        drop trigger if exists trg_enforce_identity_change_limits on public.profiles;
        create trigger trg_enforce_identity_change_limits
            before update on public.profiles
            for each row execute function public.enforce_identity_change_limits();
    end if;
end $$;

-- ============================================================================
-- 2. DISCOVERY COLUMN ALLOWLIST GRANTS (CLOSES 0002 vs 0021 DRIFT)
-- ============================================================================

grant insert (
    interests,
    languages,
    conversation_styles,
    discoverable,
    share_interests_for_discovery
) on table public.profiles to authenticated;

grant update (
    interests,
    languages,
    conversation_styles,
    discoverable,
    share_interests_for_discovery
) on table public.profiles to authenticated;

-- ============================================================================
-- 3. HARDEN search_path ON chess_prevent_audit_mutation() (0008 FIX)
-- ============================================================================

do $$
begin
    if to_regprocedure('public.chess_prevent_audit_mutation()') is not null then
        alter function public.chess_prevent_audit_mutation() set search_path = public;
    end if;
end $$;

-- ============================================================================
-- 4. SAFETY VAULT APPEALS QUEUE & DECISION RPCS (COMPLETES 0020)
-- ============================================================================

create or replace function public.vault_list_appeals(
    p_status text default 'pending',
    p_page integer default 0
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_offset integer := greatest(0, coalesce(p_page, 0)) * 30;
    v_pending_count integer := 0;
    v_rows jsonb := '[]'::jsonb;
begin
    perform public.require_vault_reviewer(false);

    select count(*)
      into v_pending_count
      from public.moderation_appeals ma
     where ma.status = 'pending';

    select coalesce(jsonb_agg(item), '[]'::jsonb)
      into v_rows
      from (
          select jsonb_build_object(
                     'id', ma.id,
                     'case_id', ma.case_id,
                     'user_id', ma.user_id,
                     'username', coalesce(nullif(p.username, ''), p.display_name, 'Unknown'),
                     'account_state', coalesce(p.account_state, 'active'),
                     'case_status', vc.status,
                     'reason_code', vc.reason_code,
                     'message', ma.message,
                     'status', ma.status,
                     'reviewer_id', ma.reviewer_id,
                     'decision_note', ma.decision_note,
                     'created_at', ma.created_at,
                     'decided_at', ma.decided_at
                 ) as item
            from public.moderation_appeals ma
            join public.vault_cases vc on vc.id = ma.case_id
            left join public.profiles p on p.id = ma.user_id
           where (
                 p_status is null
                 or p_status = 'all'
                 or ma.status = p_status
           )
           order by ma.created_at asc
           limit 30 offset v_offset
      ) q;

    insert into public.vault_access_log (case_id, actor_id, action, detail)
    values (
        null,
        v_uid,
        'list_appeals',
        jsonb_build_object('status', p_status, 'page', coalesce(p_page, 0))
    );

    return jsonb_build_object(
        'appeals', v_rows,
        'pending_count', v_pending_count
    );
end;
$$;

revoke all on function public.vault_list_appeals(text, integer) from public, anon;
grant execute on function public.vault_list_appeals(text, integer) to authenticated;

create or replace function public.vault_decide_appeal(
    p_appeal_id uuid,
    p_decision text,
    p_note text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_appeal public.moderation_appeals%rowtype;
    v_case public.vault_cases%rowtype;
    v_clean_note text := trim(coalesce(p_note, ''));
    v_now timestamptz := timezone('utc', now());
    v_next_case_status text;
    v_next_account_state text;
begin
    perform public.require_vault_reviewer(false);

    if p_decision not in ('accepted', 'rejected') then
        raise exception 'Decision must be accepted or rejected' using errcode = '22023';
    end if;

    if char_length(v_clean_note) = 0 or char_length(v_clean_note) > 500 then
        raise exception 'Decision note must be between 1 and 500 characters' using errcode = '22023';
    end if;

    select *
      into v_appeal
      from public.moderation_appeals
     where id = p_appeal_id
     for update;

    if not found then
        raise exception 'Appeal not found' using errcode = 'P0002';
    end if;

    if v_appeal.status <> 'pending' then
        raise exception 'This appeal has already been decided' using errcode = '22023';
    end if;

    select *
      into v_case
      from public.vault_cases
     where id = v_appeal.case_id
     for update;

    if not found then
        raise exception 'Linked case not found' using errcode = 'P0002';
    end if;

    -- Anti-self-review safeguard
    if v_uid = v_appeal.user_id or v_uid = v_case.subject_user_id or v_uid = v_case.reporter_user_id then
        raise exception 'Reviewer cannot decide an appeal where they are appellant, subject, or reporter' using errcode = '42501';
    end if;

    update public.moderation_appeals
       set status = p_decision,
           reviewer_id = v_uid,
           decision_note = v_clean_note,
           decided_at = v_now
     where id = p_appeal_id;

    if p_decision = 'accepted' then
        v_next_case_status := 'dismissed';
        v_next_account_state := 'active';

        update public.vault_cases
           set status = 'dismissed',
               decided_at = v_now,
               purge_after = v_now + interval '30 days'
         where id = v_case.id;

        update public.profiles
           set account_state = 'active'
         where id = v_appeal.user_id;

        insert into public.vault_decisions (case_id, reviewer_id, action, reason_code, note)
        values (v_case.id, v_uid, 'appeal_accepted', 'no_violation', v_clean_note);
    else
        select coalesce(account_state, 'active')
          into v_next_account_state
          from public.profiles
         where id = v_appeal.user_id;

        v_next_case_status := case
            when v_next_account_state in ('warned', 'disabled_under_review', 'permanently_blocked')
                then v_next_account_state
            else v_case.status
        end;

        update public.vault_cases
           set status = v_next_case_status,
               decided_at = v_now
         where id = v_case.id;

        insert into public.vault_decisions (case_id, reviewer_id, action, reason_code, note)
        values (v_case.id, v_uid, 'appeal_rejected', v_case.reason_code, v_clean_note);
    end if;

    insert into public.vault_access_log (case_id, actor_id, action, detail)
    values (
        v_case.id,
        v_uid,
        'decide_appeal',
        jsonb_build_object(
            'appeal_id', p_appeal_id,
            'decision', p_decision,
            'case_status', v_next_case_status,
            'account_state', v_next_account_state
        )
    );

    return jsonb_build_object(
        'appeal_id', p_appeal_id,
        'case_id', v_case.id,
        'status', p_decision,
        'case_status', v_next_case_status,
        'account_state', v_next_account_state
    );
end;
$$;

revoke all on function public.vault_decide_appeal(uuid, text, text) from public, anon;
grant execute on function public.vault_decide_appeal(uuid, text, text) to authenticated;
