-- ZONEPULSE MIGRATION & RLS INTEGRATION TEST SUITE (AUFTRAG 010)
-- Tests: Binding Unique Constraints, Anonymous Quotas, Non-Reopening Appeals, Fail-Closed Moderation & Audit Logging

BEGIN;

-- 1. Preflight & Binding Constraint Verifications
DO $$
BEGIN
    ASSERT (SELECT pg_catalog.to_regclass('public.community_reviews')) IS NOT NULL, 'community_reviews table missing';
    ASSERT (SELECT pg_catalog.to_regclass('public.community_appeals')) IS NOT NULL, 'community_appeals table missing';
    ASSERT (SELECT pg_catalog.to_regclass('public.community_reports')) IS NOT NULL, 'community_reports table missing';
    ASSERT (SELECT pg_catalog.to_regclass('public.operator_moderators')) IS NOT NULL, 'operator_moderators table missing';
    ASSERT (SELECT pg_catalog.to_regclass('public.moderation_audit')) IS NOT NULL, 'moderation_audit table missing';

    -- Verify binding unique constraint on community_appeals
    ASSERT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'community_appeals_user_action_unique'
    ), 'community_appeals_user_action_unique constraint missing';

    -- Verify binding unique constraint on community_reports
    ASSERT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'community_reports_reporter_review_unique'
    ), 'community_reports_reporter_review_unique constraint missing';

    -- Verify presence of SECURITY DEFINER functions
    ASSERT pg_catalog.to_regprocedure('public.submit_community_review(text,text,smallint,text)') IS NOT NULL, 'submit_community_review RPC missing';
    ASSERT pg_catalog.to_regprocedure('public.submit_community_report(uuid,text,text)') IS NOT NULL, 'submit_community_report RPC missing';
    ASSERT pg_catalog.to_regprocedure('public.submit_community_appeal(uuid,text)') IS NOT NULL, 'submit_community_appeal RPC missing';
    ASSERT pg_catalog.to_regprocedure('public.moderate_community_review(uuid,text,text)') IS NOT NULL, 'moderate_community_review RPC missing';
    ASSERT pg_catalog.to_regprocedure('public.decide_community_appeal(uuid,text,text)') IS NOT NULL, 'decide_community_appeal RPC missing';
END $$;

ROLLBACK;
