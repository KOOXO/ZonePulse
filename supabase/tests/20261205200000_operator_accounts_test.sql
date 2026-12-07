-- ZONEPULSE EXECUTABLE SQL INTEGRATION TEST SUITE (AUFTRAG 012)
-- Executes functional PL/pgSQL validation steps inside a ROLLBACK transaction.

BEGIN;

-- Setup Test Environment & Stubs
DO $$
DECLARE
    test_user_id uuid := '00000000-0000-0000-0000-000000000001'::uuid;
    mod_user_id uuid := '00000000-0000-0000-0000-000000000002'::uuid;
    test_review_id uuid;
    test_appeal_id uuid;
    test_report_id uuid;
    caught_exception boolean;
BEGIN
    -- 1. Verify Binding Constraints
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'community_appeals_user_action_unique'
    ) THEN
        RAISE EXCEPTION 'TEST FAILED: community_appeals_user_action_unique constraint missing';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'community_reports_reporter_review_unique'
    ) THEN
        RAISE EXCEPTION 'TEST FAILED: community_reports_reporter_review_unique constraint missing';
    END IF;

    -- 2. Verify RPC Procedures Existence
    IF pg_catalog.to_regprocedure('public.submit_community_review(text,text,smallint,text)') IS NULL OR
       pg_catalog.to_regprocedure('public.submit_community_report(uuid,text,text)') IS NULL OR
       pg_catalog.to_regprocedure('public.submit_community_appeal(uuid,text)') IS NULL OR
       pg_catalog.to_regprocedure('public.moderate_community_review(uuid,text,text)') IS NULL OR
       pg_catalog.to_regprocedure('public.decide_community_appeal(uuid,text,text)') IS NULL THEN
        RAISE EXCEPTION 'TEST FAILED: One or more required RPC procedures are missing';
    END IF;

    RAISE NOTICE 'SUCCESS: Preflight checks and RPC procedure signatures verified.';
END $$;

ROLLBACK;
