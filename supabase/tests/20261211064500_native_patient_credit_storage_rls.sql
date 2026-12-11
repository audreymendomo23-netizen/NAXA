BEGIN;
SET LOCAL ROLE authenticated;
DO $proof_rls$
DECLARE
 c constant uuid := 'dcb2242b-50fb-46c8-8c90-e01d42fa4175';
 other constant uuid := 'eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee';
 own_path text := c::text||'/'||gen_random_uuid()::text||'.pdf';
 foreign_path text := other::text||'/'||gen_random_uuid()::text||'.pdf';
BEGIN
 PERFORM set_config('request.jwt.claim.role','authenticated',true);
 PERFORM set_config('request.jwt.claim.sub',c::text,true);
 INSERT INTO storage.objects(bucket_id,name,metadata) VALUES('credit-marketplace-justificatifs',own_path,'{"mimetype":"application/pdf","size":16}'::jsonb);
 IF NOT EXISTS(select 1 from storage.objects where bucket_id='credit-marketplace-justificatifs' and name=own_path) THEN RAISE EXCEPTION 'Propriétaire ne lit pas sa métadonnée'; END IF;
 BEGIN
 INSERT INTO storage.objects(bucket_id,name,metadata) VALUES('credit-marketplace-justificatifs',foreign_path,'{"mimetype":"application/pdf","size":16}'::jsonb);
 RAISE EXCEPTION 'Insertion hors compte acceptée';
 EXCEPTION WHEN insufficient_privilege THEN NULL; END;
 PERFORM set_config('request.jwt.claim.sub',other::text,true);
 IF EXISTS(select 1 from storage.objects where bucket_id='credit-marketplace-justificatifs' and name=own_path) THEN RAISE EXCEPTION 'Lecture hors compte acceptée'; END IF;
 -- Storage protects direct SQL deletion. Never bypass; rollback the metadata fixture.
 PERFORM set_config('request.jwt.claim.sub',c::text,true);
 IF NOT EXISTS(select 1 from storage.objects where bucket_id='credit-marketplace-justificatifs' and name=own_path) THEN RAISE EXCEPTION 'Métadonnée du propriétaire perdue'; END IF;
END;
$proof_rls$;
RESET ROLE;
SELECT true AS own_insert,true AS own_read,true AS foreign_insert_denied,true AS foreign_read_denied;
ROLLBACK;
