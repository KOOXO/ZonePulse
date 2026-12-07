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

-- 1. Anonymous-First Review Submission with Rate Limiting & Sybil Quota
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
    total_anon_reviews integer := 0;
    recent_anon_reviews integer := 0;
    clean_comment text := nullif(btrim(requested_comment), '');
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

    -- Protections for anonymous accounts
    if is_anon then
        -- Hard total quota per anonymous user session (max 5 lifetime reviews)
        select count(*)
          into total_anon_reviews
          from public.community_reviews
         where user_id = current_user_id;

        if total_anon_reviews >= 5 then
            raise exception 'Anonymous submission quota reached (max 5 reviews). Secure your account with email to publish more.' using errcode = '42501';
        end if;

        -- Rolling window limit: max 3 reviews in 10 minutes
        select count(*)
          into recent_anon_reviews
          from public.community_reviews
         where user_id = current_user_id
           and created_at >= (now() - interval '10 minutes');

        if recent_anon_reviews >= 3 then
            raise exception 'Anonymous submission rate limit exceeded. Please wait a few minutes or secure your account.' using errcode = '42501';
        end if;

        -- Duplicate comment detection across recent anonymous submissions
        if clean_comment is not null and exists (
            select 1
              from public.community_reviews
             where user_id = current_user_id
               and comment = clean_comment
               and created_at >= (now() - interval '1 hour')
        ) then
            raise exception 'Duplicate comment submission detected.' using errcode = '42501';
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

    if clean_comment is not null and length(clean_comment) not between 1 and 2000 then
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
        clean_comment,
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

-- 2. Safe Anonymous Reporting RPC
create or replace function public.submit_community_report(
    target_review_id uuid,
    reason_category text,
    details text default null
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    current_user_id uuid := auth.uid();
    report_id uuid;
    is_anon boolean := false;
    recent_anon_reports integer := 0;
begin
    if current_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    select coalesce((auth_user.is_anonymous)::boolean, false)
      into is_anon
      from auth.users as auth_user
     where auth_user.id = current_user_id;

    -- Check target review exists and is published
    if not exists (
        select 1
          from public.community_reviews
         where id = target_review_id
           and status = 'PUBLISHED'
           and user_id <> current_user_id
    ) then
        raise exception 'Cannot report this review' using errcode = '42501';
    end if;

    -- Rate limit reports for anonymous users (max 5 reports per hour)
    if is_anon then
        select count(*)
          into recent_anon_reports
          from public.community_reports
         where reporter_id = current_user_id
           and created_at >= (now() - interval '1 hour');

        if recent_anon_reports >= 5 then
            raise exception 'Anonymous report rate limit exceeded. Please try again later.' using errcode = '42501';
        end if;
    end if;

    if reason_category not in ('ABUSE', 'HARASSMENT', 'THREATS', 'HATE', 'SPAM', 'PERSONAL_ATTACK', 'OTHER') then
        raise exception 'Invalid report category' using errcode = '22023';
    end if;

    insert into public.community_reports (
        reporter_id,
        review_id,
        reason_category,
        details,
        status
    )
    values (
        current_user_id,
        target_review_id,
        reason_category,
        nullif(btrim(details), ''),
        'OPEN'
    )
    on conflict (reporter_id, review_id) do update
        set reason_category = excluded.reason_category,
            details = excluded.details,
            status = 'OPEN',
            created_at = now()
    returning id into report_id;

    return report_id;
end;
$$;

-- 3. Safe Anonymous Appeals RPC
create or replace function public.submit_community_appeal(
    target_review_id uuid,
    appeal_statement text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    current_user_id uuid := auth.uid();
    appeal_id uuid;
    is_anon boolean := false;
    recent_anon_appeals integer := 0;
    clean_statement text := btrim(appeal_statement);
begin
    if current_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    select coalesce((auth_user.is_anonymous)::boolean, false)
      into is_anon
      from auth.users as auth_user
     where auth_user.id = current_user_id;

    if clean_statement is null or length(clean_statement) not between 10 and 2000 then
        raise exception 'Appeal statement must be between 10 and 2000 characters.' using errcode = '22023';
    end if;

    -- Verify the review belongs to current user and was rejected or removed
    if not exists (
        select 1
          from public.community_reviews
         where id = target_review_id
           and user_id = current_user_id
           and status in ('REJECTED', 'REMOVED')
    ) then
        raise exception 'Cannot appeal this review' using errcode = '42501';
    end if;

    -- Anonymous rate limit: max 3 appeals per 24 hours
    if is_anon then
        select count(*)
          into recent_anon_appeals
          from public.community_appeals
         where user_id = current_user_id
           and created_at >= (now() - interval '24 hours');

        if recent_anon_appeals >= 3 then
            raise exception 'Anonymous appeal rate limit exceeded. Please wait before appealing again.' using errcode = '42501';
        end if;
    end if;

    insert into public.community_appeals (
        user_id,
        moderation_action_id,
        statement,
        status
    )
    values (
        current_user_id,
        target_review_id,
        clean_statement,
        'PENDING'
    )
    on conflict (user_id, moderation_action_id) do update
        set statement = excluded.statement,
            status = 'PENDING',
            created_at = now()
    returning id into appeal_id;

    return appeal_id;
end;
$$;

-- 4. Authorized Moderator Action RPC (Fail-Closed Moderation)
create or replace function public.moderate_community_review(
    target_review_id uuid,
    decision text,
    reason text default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    current_user_id uuid := auth.uid();
    review_owner_id uuid;
begin
    if current_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    -- Verify moderator status
    if not exists (
        select 1
          from public.operator_moderators
         where user_id = current_user_id
           and role in ('MODERATOR', 'ADMIN')
    ) then
        raise exception 'Moderator permissions required' using errcode = '42501';
    end if;

    if decision not in ('PUBLISHED', 'REJECTED', 'REMOVED') then
        raise exception 'Invalid moderation decision' using errcode = '22023';
    end if;

    select user_id
      into review_owner_id
      from public.community_reviews
     where id = target_review_id;

    if review_owner_id is null then
        raise exception 'Review not found' using errcode = 'P0002';
    end if;

    update public.community_reviews
       set status = decision,
           moderation_reason = nullif(btrim(reason), ''),
           reviewed_by = current_user_id,
           reviewed_at = now(),
           updated_at = now()
     where id = target_review_id;

    -- Audit trail
    insert into public.moderation_audit (
        action_type,
        actor_id,
        subject_user_id,
        review_id,
        reason_category,
        decision,
        rule_version
    )
    values (
        'REVIEW_MODERATION',
        current_user_id,
        review_owner_id,
        target_review_id,
        coalesce(nullif(btrim(reason), ''), 'MODERATOR_ACTION'),
        decision,
        'v1.0'
    );
end;
$$;

revoke all on function public.submit_community_review(text, text, smallint, text) from public, anon;
revoke all on function public.submit_community_report(uuid, text, text) from public, anon;
revoke all on function public.submit_community_appeal(uuid, text) from public, anon;
revoke all on function public.moderate_community_review(uuid, text, text) from public, anon;

grant execute on function public.submit_community_review(text, text, smallint, text) to authenticated;
grant execute on function public.submit_community_report(uuid, text, text) to authenticated;
grant execute on function public.submit_community_appeal(uuid, text) to authenticated;
grant execute on function public.moderate_community_review(uuid, text, text) to authenticated;

INSERT INTO public.zonepulse_migration_history (version, migration_name)
VALUES ('20261205200000', 'operator_accounts_review_anonymous_first');

COMMIT;
