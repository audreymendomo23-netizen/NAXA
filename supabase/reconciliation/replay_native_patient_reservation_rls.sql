-- Executed on Replay 2 only on 2026-12-11; remote migration 20261211154615.
-- Production already has this RLS guard. No changes to grants or data.
SET LOCAL lock_timeout='5s';
SET LOCAL statement_timeout='30s';
DO $guard$ BEGIN
IF to_regclass('private.native_patient_reservation_requests') IS NULL OR has_table_privilege('anon','private.native_patient_reservation_requests','SELECT,INSERT,UPDATE,DELETE') OR has_table_privilege('authenticated','private.native_patient_reservation_requests','SELECT,INSERT,UPDATE,DELETE') THEN RAISE EXCEPTION 'Unexpected private reservation table or grants'; END IF;
END $guard$;
ALTER TABLE private.native_patient_reservation_requests ENABLE ROW LEVEL SECURITY;
