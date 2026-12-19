-- Migration 0019: Limit age and country changes to one post-setup change.

CREATE OR REPLACE FUNCTION public.enforce_identity_change_limits()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
declare
    v_priv boolean := public.is_service_or_db_admin();
    v_age_changed boolean := new.age is distinct from old.age;
    v_country_changed boolean := new.country_code is distinct from old.country_code;
    v_lim public.profile_identity_limits%rowtype;
begin
    if not v_priv then
        new.country_verification := old.country_verification;
        new.country_verified_at := old.country_verified_at;
        new.age_declared := old.age_declared;
        new.country_declared := old.country_declared;
    end if;

    if not (v_age_changed or v_country_changed) then
        return new;
    end if;

    insert into public.profile_identity_limits (user_id) values (old.id) on conflict (user_id) do nothing;
    select * into v_lim from public.profile_identity_limits where user_id = old.id for update;

    if v_age_changed then
        if new.age < 18 or new.age > 120 then
            raise exception 'Age must be between 18 and 120' using errcode = '23514';
        end if;
        if v_lim.age_set_at is null then
            update public.profile_identity_limits
               set age_set_at = now(), updated_at = now()
             where user_id = old.id;
        elsif not v_priv then
            if v_lim.age_change_count >= 1 then
                raise exception 'AGE_CHANGE_LIMIT_REACHED' using errcode = 'P0001';
            end if;
            update public.profile_identity_limits
               set age_change_count = v_lim.age_change_count + 1,
                   age_changed_at = now(),
                   updated_at = now()
             where user_id = old.id;
        end if;
        new.age_declared := true;
        insert into public.profile_identity_changes (user_id, field, old_value, new_value, by_privileged)
        values (old.id, 'age', old.age::text, new.age::text, v_priv);
    end if;

    if v_country_changed then
        if new.country_code !~ '^[A-Z]{2}$' then
            raise exception 'Country code must be two letters' using errcode = '23514';
        end if;
        if v_lim.country_set_at is null then
            update public.profile_identity_limits
               set country_set_at = now(), updated_at = now()
             where user_id = old.id;
        elsif not v_priv then
            if v_lim.country_change_count >= 1 then
                raise exception 'COUNTRY_CHANGE_LIMIT_REACHED' using errcode = 'P0001';
            end if;
            update public.profile_identity_limits
               set country_change_count = v_lim.country_change_count + 1,
                   country_changed_at = now(),
                   updated_at = now()
             where user_id = old.id;
        end if;
        new.country_declared := true;
        if not v_priv then
            new.country_verification := 'none';
            new.country_verified_at := null;
        end if;
        insert into public.profile_identity_changes (user_id, field, old_value, new_value, by_privileged)
        values (old.id, 'country', old.country_code, new.country_code, v_priv);
    end if;

    return new;
end;
$function$;
