-- EchoTalks Moderation Appeals Migration 0020
-- Adds user-facing restriction lookup and appeal submission RPCs.
-- Safety Vault queue viewing for appeals is added in a subsequent release.

create table if not exists public.moderation_appeals (
    id uuid primary key default gen_random_uuid(),
    case_id uuid not null references public.vault_cases(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    message text not null check (char_length(trim(message)) between 10 and 1000),
    status text not null default 'pending' check (status in ('pending', 'accepted', 'rejected')),
    reviewer_id uuid references public.profiles(id) on delete set null,
    decision_note text,
    decided_at timestamptz,
    created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_moderation_appeals_user_created
    on public.moderation_appeals (user_id, created_at desc);

create index if not exists idx_moderation_appeals_case_created
    on public.moderation_appeals (case_id, created_at desc);

alter table public.moderation_appeals enable row level security;
revoke all on table public.moderation_appeals from public, anon, authenticated;
grant select on table public.moderation_appeals to authenticated;
grant all on table public.moderation_appeals to service_role;

drop policy if exists "moderation_appeals_select_own" on public.moderation_appeals;
create policy "moderation_appeals_select_own" on public.moderation_appeals
    for select to authenticated
    using (user_id = auth.uid());

-- Returns the active restriction and latest appeal status for the signed-in user.
create or replace function public.my_active_restriction()
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_account_state text := 'active';
    v_case public.vault_cases%rowtype;
    v_has_case boolean := false;
    v_appeal public.moderation_appeals%rowtype;
    v_has_appeal boolean := false;
    v_has_pending boolean := false;
    v_has_any_for_case boolean := false;
    v_can_appeal boolean := false;
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    select coalesce(account_state, 'active')
      into v_account_state
      from public.profiles
     where id = v_uid;

    v_account_state := coalesce(v_account_state, 'active');

    select *
      into v_case
      from public.vault_cases
     where subject_user_id = v_uid
       and status in ('warned', 'disabled_under_review', 'permanently_blocked', 'appealed')
     order by coalesce(decided_at, created_at) desc, created_at desc
     limit 1;

    v_has_case := found;

    if v_has_case then
        select *
          into v_appeal
          from public.moderation_appeals
         where user_id = v_uid
           and case_id = v_case.id
         order by created_at desc
         limit 1;

        v_has_appeal := found;

        select exists (
            select 1
              from public.moderation_appeals
             where user_id = v_uid
               and case_id = v_case.id
               and status = 'pending'
        ) into v_has_pending;

        select exists (
            select 1
              from public.moderation_appeals
             where user_id = v_uid
               and case_id = v_case.id
        ) into v_has_any_for_case;

        if v_account_state in ('warned', 'disabled_under_review', 'permanently_blocked') then
            if v_account_state = 'permanently_blocked' then
                v_can_appeal := not v_has_any_for_case;
            else
                v_can_appeal := not v_has_pending;
            end if;
        end if;
    end if;

    return jsonb_build_object(
        'account_state', v_account_state,
        'case_id', case when v_has_case then v_case.id else null end,
        'reason_code', case when v_has_case then v_case.reason_code else null end,
        'decided_at', case when v_has_case then coalesce(v_case.decided_at, v_case.created_at) else null end,
        'can_appeal', v_can_appeal,
        'latest_appeal_status', case when v_has_appeal then v_appeal.status else null end,
        'latest_appeal_message', case when v_has_appeal then v_appeal.message else null end,
        'latest_appeal_created_at', case when v_has_appeal then v_appeal.created_at else null end,
        'latest_decision_note', case when v_has_appeal then v_appeal.decision_note else null end
    );
end;
$$;

revoke all on function public.my_active_restriction() from public, anon;
grant execute on function public.my_active_restriction() to authenticated;

-- Submits an appeal (10..1000 chars) for the signed-in user's restricted case.
create or replace function public.submit_appeal(
    p_case_id uuid,
    p_message text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_clean_message text := trim(coalesce(p_message, ''));
    v_account_state text := 'active';
    v_case public.vault_cases%rowtype;
    v_appeal_id uuid;
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    if p_case_id is null then
        raise exception 'Case ID is required' using errcode = '22023';
    end if;

    if char_length(v_clean_message) < 10 or char_length(v_clean_message) > 1000 then
        raise exception 'Appeal message must be between 10 and 1000 characters' using errcode = '22023';
    end if;

    select coalesce(account_state, 'active')
      into v_account_state
      from public.profiles
     where id = v_uid;

    if coalesce(v_account_state, 'active') not in ('warned', 'disabled_under_review', 'permanently_blocked') then
        raise exception 'No active restriction to appeal' using errcode = '22023';
    end if;

    select *
      into v_case
      from public.vault_cases
     where id = p_case_id
       and subject_user_id = v_uid
     for update;

    if not found then
        raise exception 'Restriction case not found' using errcode = 'P0002';
    end if;

    if v_case.status not in ('warned', 'disabled_under_review', 'permanently_blocked', 'appealed') then
        raise exception 'This case is not eligible for appeal' using errcode = '22023';
    end if;

    if exists (
        select 1
          from public.moderation_appeals
         where case_id = p_case_id
           and user_id = v_uid
           and status = 'pending'
    ) then
        raise exception 'An appeal is already pending review' using errcode = '22023';
    end if;

    if v_account_state = 'permanently_blocked' and exists (
        select 1
          from public.moderation_appeals
         where case_id = p_case_id
           and user_id = v_uid
    ) then
        raise exception 'You have already submitted an appeal for this permanent block' using errcode = '22023';
    end if;

    insert into public.moderation_appeals (case_id, user_id, message, status)
    values (p_case_id, v_uid, v_clean_message, 'pending')
    returning id into v_appeal_id;

    if v_case.status in ('warned', 'disabled_under_review') then
        update public.vault_cases
           set status = 'appealed'
         where id = p_case_id;
    end if;

    insert into public.vault_access_log (case_id, actor_id, action, detail)
    values (
        p_case_id,
        v_uid,
        'submit_appeal',
        jsonb_build_object('appeal_id', v_appeal_id, 'account_state', v_account_state)
    );

    return jsonb_build_object(
        'appeal_id', v_appeal_id,
        'case_id', p_case_id,
        'status', 'pending'
    );
end;
$$;

revoke all on function public.submit_appeal(uuid, text) from public, anon;
grant execute on function public.submit_appeal(uuid, text) to authenticated;
