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

-- Fix 1: Ensure binding UNIQUE constraints exist on community_appeals and community_reports
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'community_appeals_user_action_unique'
    ) THEN
        ALTER TABLE public.community_appeals
            ADD CONSTRAINT community_appeals_user_action_unique
            UNIQUE (user_id, moderation_action_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'community_reports_reporter_review_unique'
    ) THEN
        ALTER TABLE public.community_reports
            ADD CONSTRAINT community_reports_reporter_review_unique
            UNIQUE (reporter_id, review_id);
    END IF;
END $$;

-- 1. Anonymous-First Review Submission with Atomic Locking & Sybil Quotas
CREATE OR REPLACE FUNCTION public.submit_community_review(
    requested_content_type text,
    requested_content_id text,
    requested_rating smallint,
    requested_comment text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    current_user_id uuid := auth.uid();
    review_id uuid;
    is_anon boolean := false;
    total_anon_reviews integer := 0;
    recent_anon_reviews integer := 0;
    clean_comment text := nullif(btrim(requested_comment), '');
BEGIN
    IF current_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '28000';
    END IF;

    -- Atomic Lock: Serialize concurrent requests from the exact same user ID to guarantee strict rate limiting
    PERFORM 1
       FROM auth.users
      WHERE id = current_user_id
        FOR UPDATE;

    SELECT COALESCE((auth_user.is_anonymous)::boolean, false)
      INTO is_anon
      FROM auth.users AS auth_user
     WHERE auth_user.id = current_user_id;

    IF NOT EXISTS (
        SELECT 1
        FROM auth.users AS auth_user
        JOIN public.operator_profiles AS profile ON profile.id = auth_user.id
        WHERE auth_user.id = current_user_id
          AND (
              auth_user.is_anonymous IS TRUE
              OR auth_user.email_confirmed_at IS NOT NULL
          )
    ) THEN
        RAISE EXCEPTION 'Anonymous or verified account with operator profile required' USING errcode = '42501';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.community_bans AS ban
        WHERE ban.user_id = current_user_id
          AND ban.starts_at <= now()
          AND (ban.expires_at IS NULL OR ban.expires_at > now())
    ) THEN
        RAISE EXCEPTION 'Community access is restricted' USING errcode = '42501';
    END IF;

    -- Protections for anonymous accounts
    IF is_anon THEN
        -- Hard total quota per anonymous user session (max 5 lifetime reviews)
        SELECT count(*)
          INTO total_anon_reviews
          FROM public.community_reviews
         WHERE user_id = current_user_id;

        IF total_anon_reviews >= 5 THEN
            RAISE EXCEPTION 'Anonymous submission quota reached (max 5 reviews). Secure your account with email to publish more.' USING errcode = '42501';
        END IF;

        -- Rolling window limit: max 3 reviews in 10 minutes
        SELECT count(*)
          INTO recent_anon_reviews
          FROM public.community_reviews
         WHERE user_id = current_user_id
           AND created_at >= (now() - interval '10 minutes');

        IF recent_anon_reviews >= 3 THEN
            RAISE EXCEPTION 'Anonymous submission rate limit exceeded. Please wait a few minutes or secure your account.' USING errcode = '42501';
        END IF;

        -- Duplicate comment detection across recent anonymous submissions
        IF clean_comment IS NOT NULL AND EXISTS (
            SELECT 1
              FROM public.community_reviews
             WHERE user_id = current_user_id
               AND comment = clean_comment
               AND created_at >= (now() - interval '1 hour')
        ) THEN
            RAISE EXCEPTION 'Duplicate comment submission detected.' USING errcode = '42501';
        END IF;
    END IF;

    IF requested_content_type NOT IN ('WEAPON', 'BUILD', 'LOADOUT') THEN
        RAISE EXCEPTION 'Unsupported review target' USING errcode = '22023';
    END IF;

    IF requested_content_id IS NULL OR length(btrim(requested_content_id)) NOT BETWEEN 1 AND 160 THEN
        RAISE EXCEPTION 'Review target id is invalid' USING errcode = '22023';
    END IF;

    IF requested_rating IS NOT NULL AND requested_rating NOT BETWEEN 1 AND 5 THEN
        RAISE EXCEPTION 'Rating must be between 1 and 5' USING errcode = '22023';
    END IF;

    IF clean_comment IS NOT NULL AND length(clean_comment) NOT BETWEEN 1 AND 2000 THEN
        RAISE EXCEPTION 'Comment length is invalid' USING errcode = '22023';
    END IF;

    INSERT INTO public.community_reviews (
        user_id,
        content_type,
        content_id,
        rating,
        comment,
        status
    )
    VALUES (
        current_user_id,
        requested_content_type,
        btrim(requested_content_id),
        requested_rating,
        clean_comment,
        'PENDING'
    )
    ON CONFLICT (user_id, content_type, content_id) DO UPDATE
        SET rating = excluded.rating,
            comment = excluded.comment,
            status = 'PENDING',
            moderation_provider = NULL,
            moderation_rule_version = NULL,
            moderation_reason = NULL,
            reviewed_by = NULL,
            reviewed_at = NULL,
            updated_at = now()
    RETURNING id INTO review_id;

    RETURN review_id;
END;
$$;

-- 2. Safe Anonymous Reporting RPC with Atomic Locking & Fixed Timestamp
CREATE OR REPLACE FUNCTION public.submit_community_report(
    target_review_id uuid,
    reason_category text,
    details text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    current_user_id uuid := auth.uid();
    report_id uuid;
    is_anon boolean := false;
    recent_anon_reports integer := 0;
BEGIN
    IF current_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '28000';
    END IF;

    -- Atomic Lock: Serialize concurrent requests from the exact same user ID
    PERFORM 1
       FROM auth.users
      WHERE id = current_user_id
        FOR UPDATE;

    SELECT COALESCE((auth_user.is_anonymous)::boolean, false)
      INTO is_anon
      FROM auth.users AS auth_user
     WHERE auth_user.id = current_user_id;

    -- Check target review exists and is published
    IF NOT EXISTS (
        SELECT 1
          FROM public.community_reviews
         WHERE id = target_review_id
           AND status = 'PUBLISHED'
           AND user_id <> current_user_id
    ) THEN
        RAISE EXCEPTION 'Cannot report this review' USING errcode = '42501';
    END IF;

    -- Rate limit reports for anonymous users (max 5 reports per hour)
    IF is_anon THEN
        SELECT count(*)
          INTO recent_anon_reports
          FROM public.community_reports
         WHERE reporter_id = current_user_id
           AND created_at >= (now() - interval '1 hour');

        IF recent_anon_reports >= 5 THEN
            RAISE EXCEPTION 'Anonymous report rate limit exceeded. Please try again later.' USING errcode = '42501';
        END IF;
    END IF;

    IF reason_category NOT IN ('ABUSE', 'HARASSMENT', 'THREATS', 'HATE', 'SPAM', 'PERSONAL_ATTACK', 'OTHER') THEN
        RAISE EXCEPTION 'Invalid report category' USING errcode = '22023';
    END IF;

    INSERT INTO public.community_reports (
        reporter_id,
        review_id,
        reason_category,
        details,
        status
    )
    VALUES (
        current_user_id,
        target_review_id,
        reason_category,
        nullif(btrim(details), ''),
        'OPEN'
    )
    ON CONFLICT (reporter_id, review_id) DO UPDATE
        SET reason_category = excluded.reason_category,
            details = excluded.details,
            status = 'OPEN'
    RETURNING id INTO report_id;

    RETURN report_id;
END;
$$;

-- 3. Safe Anonymous Appeals RPC with Strict Non-Reopening Protection
CREATE OR REPLACE FUNCTION public.submit_community_appeal(
    target_review_id uuid,
    appeal_statement text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    current_user_id uuid := auth.uid();
    appeal_id uuid;
    is_anon boolean := false;
    recent_anon_appeals integer := 0;
    clean_statement text := btrim(appeal_statement);
    existing_appeal_status text;
BEGIN
    IF current_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '28000';
    END IF;

    -- Atomic Lock: Serialize concurrent requests from the exact same user ID
    PERFORM 1
       FROM auth.users
      WHERE id = current_user_id
        FOR UPDATE;

    SELECT COALESCE((auth_user.is_anonymous)::boolean, false)
      INTO is_anon
      FROM auth.users AS auth_user
     WHERE auth_user.id = current_user_id;

    IF clean_statement IS NULL OR length(clean_statement) NOT BETWEEN 10 AND 2000 THEN
        RAISE EXCEPTION 'Appeal statement must be between 10 and 2000 characters.' USING errcode = '22023';
    END IF;

    -- Verify the review belongs to current user and was rejected or removed
    IF NOT EXISTS (
        SELECT 1
          FROM public.community_reviews
         WHERE id = target_review_id
           AND user_id = current_user_id
           AND status IN ('REJECTED', 'REMOVED')
    ) THEN
        RAISE EXCEPTION 'Cannot appeal this review' USING errcode = '42501';
    END IF;

    -- Check if an appeal already exists for this moderation action
    SELECT status
      INTO existing_appeal_status
      FROM public.community_appeals
     WHERE user_id = current_user_id
       AND moderation_action_id = target_review_id;

    -- If appeal has already been decided (UPHELD or REVERSED), forbid re-opening!
    IF existing_appeal_status IN ('UPHELD', 'REVERSED') THEN
        RAISE EXCEPTION 'This moderation decision has already been finalized and cannot be re-appealed.' USING errcode = '42501';
    END IF;

    -- Anonymous rate limit: max 3 appeals per 24 hours
    IF is_anon THEN
        SELECT count(*)
          INTO recent_anon_appeals
          FROM public.community_appeals
         WHERE user_id = current_user_id
           AND created_at >= (now() - interval '24 hours');

        IF recent_anon_appeals >= 3 AND existing_appeal_status IS NULL THEN
            RAISE EXCEPTION 'Anonymous appeal rate limit exceeded. Please wait before appealing again.' USING errcode = '42501';
        END IF;
    END IF;

    INSERT INTO public.community_appeals (
        user_id,
        moderation_action_id,
        statement,
        status
    )
    VALUES (
        current_user_id,
        target_review_id,
        clean_statement,
        'PENDING'
    )
    ON CONFLICT (user_id, moderation_action_id) DO UPDATE
        SET statement = excluded.statement,
            status = 'PENDING',
            created_at = now()
    RETURNING id INTO appeal_id;

    RETURN appeal_id;
END;
$$;

-- 4. Authorized Moderator Action RPC for Reviews (Fail-Closed Moderation)
CREATE OR REPLACE FUNCTION public.moderate_community_review(
    target_review_id uuid,
    decision text,
    reason text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    current_user_id uuid := auth.uid();
    review_owner_id uuid;
BEGIN
    IF current_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '28000';
    END IF;

    -- Verify moderator status
    IF NOT EXISTS (
        SELECT 1
          FROM public.operator_moderators
         WHERE user_id = current_user_id
           AND role IN ('MODERATOR', 'ADMIN')
    ) THEN
        RAISE EXCEPTION 'Moderator permissions required' USING errcode = '42501';
    END IF;

    IF decision NOT IN ('PUBLISHED', 'REJECTED', 'REMOVED') THEN
        RAISE EXCEPTION 'Invalid moderation decision' USING errcode = '22023';
    END IF;

    SELECT user_id
      INTO review_owner_id
      FROM public.community_reviews
     WHERE id = target_review_id;

    IF review_owner_id IS NULL THEN
        RAISE EXCEPTION 'Review not found' USING errcode = 'P0002';
    END IF;

    UPDATE public.community_reviews
       SET status = decision,
           moderation_reason = nullif(btrim(reason), ''),
           reviewed_by = current_user_id,
           reviewed_at = now(),
           updated_at = now()
     WHERE id = target_review_id;

    -- Audit trail
    INSERT INTO public.moderation_audit (
        action_type,
        actor_id,
        subject_user_id,
        review_id,
        reason_category,
        decision,
        rule_version
    )
    VALUES (
        'REVIEW_MODERATION',
        current_user_id,
        review_owner_id,
        target_review_id,
        COALESCE(nullif(btrim(reason), ''), 'MODERATOR_ACTION'),
        decision,
        'v1.0'
    );
END;
$$;

-- 5. Authorized Moderator Action RPC for Appeals with Atomic Review Restore
CREATE OR REPLACE FUNCTION public.decide_community_appeal(
    target_appeal_id uuid,
    decision text,
    statement_reason text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    current_user_id uuid := auth.uid();
    appeal_owner_id uuid;
    action_review_id uuid;
    current_appeal_status text;
    current_review_status text;
BEGIN
    IF current_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '28000';
    END IF;

    -- Verify moderator status
    IF NOT EXISTS (
        SELECT 1
          FROM public.operator_moderators
         WHERE user_id = current_user_id
           AND role IN ('MODERATOR', 'ADMIN')
    ) THEN
        RAISE EXCEPTION 'Moderator permissions required' USING errcode = '42501';
    END IF;

    IF decision NOT IN ('UPHELD', 'REVERSED') THEN
        RAISE EXCEPTION 'Invalid appeal decision. Must be UPHELD or REVERSED.' USING errcode = '22023';
    END IF;

    -- Atomic Lock: Lock the target appeal row FOR UPDATE
    SELECT user_id, moderation_action_id, status
      INTO appeal_owner_id, action_review_id, current_appeal_status
      FROM public.community_appeals
     WHERE id = target_appeal_id
       FOR UPDATE;

    IF appeal_owner_id IS NULL THEN
        RAISE EXCEPTION 'Appeal not found' USING errcode = 'P0002';
    END IF;

    -- Strict State Guard: Only PENDING appeals can be decided by a moderator
    IF current_appeal_status <> 'PENDING' THEN
        RAISE EXCEPTION 'This appeal has already been decided (%s).', current_appeal_status USING errcode = '42501';
    END IF;

    -- Update appeal status and auditor stamps
    UPDATE public.community_appeals
       SET status = decision,
           reviewed_by = current_user_id,
           reviewed_at = now()
     WHERE id = target_appeal_id;

    -- If the appeal is REVERSED, lock and restore review to PUBLISHED
    IF decision = 'REVERSED' THEN
        SELECT status
          INTO current_review_status
          FROM public.community_reviews
         WHERE id = action_review_id
           AND user_id = appeal_owner_id
           FOR UPDATE;

        IF current_review_status IS NULL OR current_review_status NOT IN ('REJECTED', 'REMOVED') THEN
            RAISE EXCEPTION 'Cannot reverse appeal: review is not in REJECTED or REMOVED state' USING errcode = '42501';
        END IF;

        UPDATE public.community_reviews
           SET status = 'PUBLISHED',
               moderation_reason = 'APPEAL_REVERSED',
               reviewed_by = current_user_id,
               reviewed_at = now(),
               updated_at = now()
         WHERE id = action_review_id;
    END IF;

    -- Audit trail entry
    INSERT INTO public.moderation_audit (
        action_type,
        actor_id,
        subject_user_id,
        review_id,
        reason_category,
        decision,
        rule_version
    )
    VALUES (
        'APPEAL_DECISION',
        current_user_id,
        appeal_owner_id,
        action_review_id,
        COALESCE(nullif(btrim(statement_reason), ''), 'APPEAL_REVIEW'),
        decision,
        'v1.0'
    );
END;
$$;

REVOKE ALL ON FUNCTION public.submit_community_review(text, text, smallint, text) FROM public, anon;
REVOKE ALL ON FUNCTION public.submit_community_report(uuid, text, text) FROM public, anon;
REVOKE ALL ON FUNCTION public.submit_community_appeal(uuid, text) FROM public, anon;
REVOKE ALL ON FUNCTION public.moderate_community_review(uuid, text, text) FROM public, anon;
REVOKE ALL ON FUNCTION public.decide_community_appeal(uuid, text, text) FROM public, anon;

GRANT EXECUTE ON FUNCTION public.submit_community_review(text, text, smallint, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.submit_community_report(uuid, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.submit_community_appeal(uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.moderate_community_review(uuid, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.decide_community_appeal(uuid, text, text) TO authenticated;

INSERT INTO public.zonepulse_migration_history (version, migration_name)
VALUES ('20261205200000', 'operator_accounts_review_anonymous_first');

COMMIT;
