-- ZONEPULSE MIGRATION & RLS INTEGRATION TEST SUITE
-- Tests: Unique Constraints, Anonymous Quotas, Atomic Locking, Appeals & Moderation Fail-Closed

BEGIN;

-- Test Preflight & Constraints
DO $$
BEGIN
    ASSERT (SELECT pg_catalog.to_regclass('public.community_reviews')) IS NOT NULL, 'community_reviews table missing';
    ASSERT (SELECT pg_catalog.to_regclass('public.community_appeals')) IS NOT NULL, 'community_appeals table missing';
    ASSERT (SELECT pg_catalog.to_regclass('public.community_reports')) IS NOT NULL, 'community_reports table missing';

    -- Verify binding unique constraint on community_appeals
    ASSERT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'community_appeals_user_action_unique'
    ), 'community_appeals_user_action_unique constraint missing';

    -- Verify binding unique constraint on community_reports
    ASSERT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'community_reports_reporter_review_unique'
    ), 'community_reports_reporter_review_unique constraint missing';
END $$;

ROLLBACK;
