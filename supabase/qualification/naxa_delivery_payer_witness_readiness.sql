-- Read-only admission inventory. This inventory alone must never enable the pilot.
begin read only;
with probe as (
 select to_regclass('naxa_delivery_authorization_pilot.canonical_payer_witness') as witness,
        to_regprocedure('public.naxa_delivery_pilot_dispatch_ingestion()') as worker,
        to_regprocedure('public.naxa_delivery_pilot_bind_canonical(uuid,uuid)') as binder,
        to_regclass('public.naxa_delivery_payment_confirmations') as canonical_receipts
)
select witness is not null as private_witness_exists,
       worker is not null as dispatcher_exists,
       binder is not null as binder_exists,
       canonical_receipts is not null as canonical_receipts_exist,
       case when witness is null then false else
         not pg_catalog.has_table_privilege('anon',witness,'INSERT,UPDATE,DELETE')
         and not pg_catalog.has_table_privilege('authenticated',witness,'INSERT,UPDATE,DELETE')
         and not pg_catalog.has_table_privilege('service_role',witness,'INSERT,UPDATE,DELETE')
       end as witness_not_directly_writable,
       false as operator_source_qualified,
       false as activation_eligible
from probe;
rollback;
