BEGIN;

DO $preflight$
BEGIN
    IF pg_catalog.to_regclass('public.zonepulse_migration_history') IS NULL THEN
        RAISE EXCEPTION 'Run 20261205185000_zonepulse_migration_history.sql first';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205193000'
    ) THEN
        RAISE EXCEPTION
            'Run and verify 20261205193000_operator_accounts_access_hardening.sql first';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205194500'
    ) THEN
        RAISE EXCEPTION 'This migration is already recorded; do not rerun it';
    END IF;

    IF pg_catalog.to_regprocedure('public.reserve_operator_name(text,text)') IS NULL THEN
        RAISE EXCEPTION 'Expected base function public.reserve_operator_name is missing';
    END IF;
END;
$preflight$;

create or replace function public.reserve_operator_name(
    requested_name text,
    requested_avatar_id text default 'signal'
)
returns setof public.operator_profiles
language plpgsql
security definer
set search_path = ''
as $$
declare
    normalized_name text := lower(btrim(requested_name));
    current_user_id uuid := auth.uid();
begin
    if current_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    if not exists (
        select 1
        from auth.users as auth_user
        where auth_user.id = current_user_id
          and (
              auth_user.is_anonymous is true
              or auth_user.email_confirmed_at is not null
          )
    ) then
        raise exception 'Anonymous or verified account required' using errcode = '42501';
    end if;

    if normalized_name is null or normalized_name !~ '^[a-z0-9_]{3,20}$' then
        raise exception 'Invalid operator name' using errcode = '22023';
    end if;

    if requested_avatar_id is null
       or requested_avatar_id not in ('signal', 'recon', 'medic', 'breach') then
        raise exception 'Invalid avatar' using errcode = '22023';
    end if;

    if exists (
        select 1
        from public.reserved_operator_names as reserved
        where reserved.name_normalized = normalized_name
    ) then
        raise exception 'Operator name is reserved' using errcode = '23505';
    end if;

    return query
    insert into public.operator_profiles as profile (id, operator_name, avatar_id)
    values (current_user_id, btrim(requested_name), requested_avatar_id)
    on conflict (id) do update
        set operator_name = excluded.operator_name,
            avatar_id = excluded.avatar_id,
            updated_at = now()
    returning profile.*;
end;
$$;

revoke all on function public.reserve_operator_name(text, text) from public, anon;
grant execute on function public.reserve_operator_name(text, text) to authenticated;

INSERT INTO public.zonepulse_migration_history (version, migration_name)
VALUES ('20261205194500', 'operator_accounts_anonymous_first');

COMMIT;
