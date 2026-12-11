-- Read-only release gate: no privileges or data are modified.
-- Run on the intended target before merging/deploying BULK02.
WITH required_functions(signature) AS (VALUES
  ('public.client_credit_marketplace_soumettre(uuid,jsonb,text,date,text)'),
  ('public.naxa_patient_credit_submit_once(uuid,text,jsonb,text,date)'),
  ('public.naxa_patient_delivery_once(uuid,uuid,jsonb,jsonb)'),
  ('public.naxa_business_function(uuid)'),
  ('public.naxa_can_approve_client_credit(uuid,integer)'),
  ('public.vente_reservation_credit_finaliser(uuid,uuid,text)'),
  ('public.vente_credit_finaliser(uuid,text)'),
  ('public.client_credit_rembourser(uuid,integer,mode_paiement_caisse,text,text,uuid,boolean,boolean,boolean)')
), required_columns(table_name,column_name) AS (VALUES
  ('client_credit_requests','origine'),
  ('client_credit_requests','telephone_demande'),
  ('client_credit_requests','date_remboursement'),
  ('client_credit_requests','justificatif_path'),
  ('client_credit_requests','panier_items'),
  ('client_credit_requests','reservation_id'),
  ('reservations','credit_request_id')
), gates AS (
  SELECT 'RPC '||signature AS requirement, to_regprocedure(signature) IS NOT NULL AS ready FROM required_functions
  UNION ALL
  SELECT 'column public.'||r.table_name||'.'||r.column_name,
    EXISTS(SELECT 1 FROM information_schema.columns c WHERE c.table_schema='public' AND c.table_name=r.table_name AND c.column_name=r.column_name)
  FROM required_columns r
  UNION ALL SELECT 'private idempotency table', to_regclass('private.native_patient_credit_requests') IS NOT NULL
  UNION ALL SELECT 'private proof bucket', EXISTS(SELECT 1 FROM storage.buckets WHERE id='credit-marketplace-justificatifs' AND NOT public AND file_size_limit=10485760)
  UNION ALL SELECT 'credit accounting operations', to_regclass('public.client_credit_operations') IS NOT NULL
  UNION ALL SELECT 'receipt MTN mapping', COALESCE(pg_get_functiondef(to_regprocedure('public.naxa_reservation_receipt_snapshot()')) LIKE '%when v_canal=''mtn_momo'' then ''mtn_marchand''%',false)
  UNION ALL SELECT 'receipt cash delivery mapping', COALESCE(pg_get_functiondef(to_regprocedure('public.naxa_reservation_receipt_snapshot()')) LIKE '%new.mode=''commande'' then ''especes_livraison''%',false)
)
SELECT count(*) AS controls, count(*) FILTER (WHERE ready) AS ready,
       count(*) FILTER (WHERE NOT ready) AS missing,
       jsonb_agg(requirement ORDER BY requirement) FILTER (WHERE NOT ready) AS missing_requirements
FROM gates;
