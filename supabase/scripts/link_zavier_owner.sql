-- EchoTalks Official Owner Linking Script (Idempotent, Zero-Secret)
-- ============================================================================
-- INSTRUCTIONS FOR SUPABASE DASHBOARD:
-- 1. First create/sign in to your owner account via Supabase Auth
--    (Dashboard -> Authentication -> Users -> Add user, or sign in via the app).
-- 2. Open SQL Editor -> "+ New query".
-- 3. Replace 'REPLACE_WITH_OWNER_EMAIL@example.com' below with that account's email.
-- 4. Paste this entire script and click "Run".
--
-- NOTE: No passwords, static UIDs, or personal emails are embedded in this script.
-- It only links an existing auth.users row to public.profiles as Official Owner.
-- ============================================================================

do $$
declare
    v_owner_email text := 'REPLACE_WITH_OWNER_EMAIL@example.com';
    v_owner_uid uuid;
begin
    if v_owner_email = 'REPLACE_WITH_OWNER_EMAIL@example.com'
       or coalesce(trim(v_owner_email), '') = '' then
        raise exception 'Replace v_owner_email with the existing owner auth.users email before running.';
    end if;

    -- Temporarily set owner transfer flag to satisfy trigger invariants
    perform set_config('echotalk.owner_transfer_active', 'true', true);

    -- 1. Locate existing auth user (never embeds or resets passwords)
    select id
      into v_owner_uid
      from auth.users
     where lower(email) = lower(trim(v_owner_email))
     limit 1;

    if v_owner_uid is null then
        raise exception 'No auth.users account found for %. Create the account in Supabase Auth first.', v_owner_email;
    end if;

    -- 2. Ensure email is confirmed so password and username sign-in work immediately
    update auth.users
       set email_confirmed_at = coalesce(email_confirmed_at, timezone('utc', now())),
           updated_at = timezone('utc', now())
     where id = v_owner_uid;

    -- 3. Clear 'zavier' username and owner role from any other accounts
    update public.profiles
       set username = 'user_' || left(id::text, 8),
           updated_at = timezone('utc', now())
     where lower(username) = 'zavier'
       and id <> v_owner_uid;

    update public.profiles
       set is_official_owner = false,
           role = case when role = 'owner' then 'admin' else role end,
           updated_at = timezone('utc', now())
     where (is_official_owner = true or role = 'owner')
       and id <> v_owner_uid;

    -- 4. Upsert Official Owner profile
    insert into public.profiles (
        id,
        username,
        display_name,
        role,
        is_official_owner,
        is_verified,
        verification_status,
        account_state,
        profile_completed,
        onboarding_completed,
        visibility_public,
        is_deactivated,
        bio,
        country,
        country_code,
        country_declared,
        country_verification,
        country_verified_at,
        age_declared,
        created_at,
        updated_at
    )
    values (
        v_owner_uid,
        'zavier',
        'Zavier',
        'owner',
        true,
        true,
        'approved',
        'active',
        true,
        true,
        true,
        false,
        'Official EchoTalks App Owner & Founder.',
        'United States',
        'US',
        true,
        'id_verified',
        timezone('utc', now()),
        true,
        timezone('utc', now()),
        timezone('utc', now())
    )
    on conflict (id) do update
        set username = 'zavier',
            display_name = coalesce(nullif(trim(public.profiles.display_name), ''), 'Zavier'),
            role = 'owner',
            is_official_owner = true,
            is_verified = true,
            verification_status = 'approved',
            account_state = 'active',
            is_deactivated = false,
            profile_completed = true,
            onboarding_completed = true,
            bio = coalesce(nullif(trim(public.profiles.bio), ''), 'Official EchoTalks App Owner & Founder.'),
            country = coalesce(nullif(trim(public.profiles.country), ''), 'United States'),
            country_code = coalesce(nullif(trim(public.profiles.country_code), ''), 'US'),
            country_declared = true,
            country_verification = case
                when coalesce(public.profiles.country_verification, 'none') in ('none', '') then 'id_verified'
                else public.profiles.country_verification
            end,
            updated_at = timezone('utc', now());

    -- 5. Ensure profile_identity_limits exists
    if to_regclass('public.profile_identity_limits') is not null then
        insert into public.profile_identity_limits (user_id, age_set_at, age_change_count, country_set_at, country_change_count)
        values (v_owner_uid, timezone('utc', now()), 0, timezone('utc', now()), 0)
        on conflict (user_id) do nothing;
    end if;

    -- 6. Ensure user_preferences exists
    insert into public.user_preferences (user_id)
    values (v_owner_uid)
    on conflict (user_id) do nothing;

    -- 7. Grant Safety Vault Senior Reviewer role
    if to_regclass('public.vault_reviewers') is not null then
        insert into public.vault_reviewers (user_id, role, granted_by)
        values (v_owner_uid, 'senior_reviewer', v_owner_uid)
        on conflict (user_id) do update
            set role = 'senior_reviewer',
                granted_by = excluded.granted_by;
    end if;

    -- 8. Record audit log entry (without storing raw email PII)
    if to_regclass('public.owner_audit_log') is not null then
        insert into public.owner_audit_log (actor_id, action, target_user_id, detail)
        values (
            v_owner_uid,
            'OFFICIAL_OWNER_LINKED',
            v_owner_uid,
            jsonb_build_object(
                'username', 'zavier',
                'role', 'owner',
                'is_official_owner', true
            )
        );
    end if;

    raise notice 'SUCCESS: Official owner account linked for UID %', v_owner_uid;
end $$;
