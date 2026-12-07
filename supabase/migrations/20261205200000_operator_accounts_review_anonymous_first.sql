BEGIN;

DO $preflight$
BEGIN
    IF pg_catalog.to_regclass('public.zonepulse_migration_history') IS NULL THEN
        RAISE EXCEPTION 'Run 20261205185000_zonepulse_migration_history.sql first';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205194500'
    ) THEN
        RAISE EXCEPTION
            'Run and verify 20261205194500_operator_accounts_anonymous_first.sql first';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205200000'
    ) THEN
        RAISE EXCEPTION 'This migration is already recorded; do not rerun it';
    END IF;

    IF pg_catalog.to_regprocedure('public.submit_community_review(text,text,smallint,text)') IS NULL THEN
        RAISE EXCEPTION 'Expected base function public.submit_community_review is missing';
    END IF;
END;
$preflight$;

create or replace function public.submit_community_review(
    requested_content_type text,
    requested_content_id text,
    requested_rating smallint,
    requested_comment text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    current_user_id uuid := auth.uid();
    review_id uuid;
    is_anon boolean := false;
    recent_anon_reviews integer := 0;
begin
    if current_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    select coalesce((auth_user.is_anonymous)::boolean, false)
      into is_anon
      from auth.users as auth_user
     where auth_user.id = current_user_id;

    if not exists (
        select 1
        from auth.users as auth_user
        join public.operator_profiles as profile on profile.id = auth_user.id
        where auth_user.id = current_user_id
          and (
              auth_user.is_anonymous is true
              or auth_user.email_confirmed_at is not null
          )
    ) then
        raise exception 'Anonymous or verified account with operator profile required' using errcode = '42501';
    end if;

    if exists (
        select 1
        from public.community_bans as ban
        where ban.user_id = current_user_id
          and ban.starts_at <= now()
          and (ban.expires_at is null or ban.expires_at > now())
    ) then
        raise exception 'Community access is restricted' using errcode = '42501';
    end if;

    -- Rate limiting for anonymous reviews: max 3 review submissions within 10 minutes
    if is_anon then
        select count(*)
          into recent_anon_reviews
          from public.community_reviews
         where user_id = current_user_id
           and created_at >= (now() - interval '10 minutes');

        if recent_anon_reviews >= 3 then
            raise exception 'Anonymous submission rate limit exceeded. Please wait or secure your account.' using errcode = '42501';
        end if;
    end if;

    if requested_content_type not in ('WEAPON', 'BUILD', 'LOADOUT') then
        raise exception 'Unsupported review target' using errcode = '22023';
    end if;

    if requested_content_id is null or length(btrim(requested_content_id)) not between 1 and 160 then
        raise exception 'Review target id is invalid' using errcode = '22023';
    end if;

    if requested_rating is not null and requested_rating not between 1 and 5 then
        raise exception 'Rating must be between 1 and 5' using errcode = '22023';
    end if;

    if requested_comment is not null and length(btrim(requested_comment)) not between 1 and 2000 then
        raise exception 'Comment length is invalid' using errcode = '22023';
    end if;

    insert into public.community_reviews (
        user_id,
        content_type,
        content_id,
        rating,
        comment,
        status
    )
    values (
        current_user_id,
        requested_content_type,
        btrim(requested_content_id),
        requested_rating,
        nullif(btrim(requested_comment), ''),
        'PENDING'
    )
    on conflict (user_id, content_type, content_id) do update
        set rating = excluded.rating,
            comment = excluded.comment,
            status = 'PENDING',
            moderation_provider = null,
            moderation_rule_version = null,
            moderation_reason = null,
            reviewed_by = null,
            reviewed_at = null,
            updated_at = now()
    returning id into review_id;

    return review_id;
end;
$$;

revoke all on function public.submit_community_review(text, text, smallint, text) from public, anon;
grant execute on function public.submit_community_review(text, text, smallint, text) to authenticated;

INSERT INTO public.zonepulse_migration_history (version, migration_name)
VALUES ('20261205200000', 'operator_accounts_review_anonymous_first');

COMMIT;
