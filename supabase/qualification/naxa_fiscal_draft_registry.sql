-- Qualification candidate, not a deployed migration. No official invoice number or DGI claim.
begin;
create table public.naxa_fiscal_dossier_versions(
 pharmacie_id uuid not null, revision bigint not null check(revision>0), actor_id uuid not null,
 dossier jsonb not null check(jsonb_typeof(dossier)='object' and octet_length(dossier::text)<=16384),
 created_at timestamptz not null default clock_timestamp(),
 primary key(pharmacie_id,revision)
);
create table public.naxa_fiscal_sale_drafts(
 pharmacie_id uuid not null, vente_id uuid not null, dossier_revision bigint not null,
 source_sha256 text not null check(source_sha256 ~ '^[a-f0-9]{64}$'),
 draft jsonb not null check(jsonb_typeof(draft)='object' and octet_length(draft::text)<=1048576 and draft->>'status' is not distinct from 'draft_review_required' and draft->'numberAssigned' is not distinct from 'false'::jsonb and draft->'dgiCertified' is not distinct from 'false'::jsonb and not (draft ? 'invoiceNumber') and not (draft ? 'dgiAcknowledgement')),
 created_at timestamptz not null default clock_timestamp(),
 primary key(pharmacie_id,vente_id),
 foreign key(pharmacie_id,dossier_revision) references public.naxa_fiscal_dossier_versions(pharmacie_id,revision)
);
alter table public.naxa_fiscal_dossier_versions enable row level security;
alter table public.naxa_fiscal_sale_drafts enable row level security;
revoke all on public.naxa_fiscal_dossier_versions,public.naxa_fiscal_sale_drafts from public,anon,authenticated,service_role;
grant select on public.naxa_fiscal_dossier_versions,public.naxa_fiscal_sale_drafts to service_role;
-- Server-only adapter. Never expose this RPC to cashier/client; the future server
-- caller must verify current scope, actual source sale and reviewed rules first.
create function public.naxa_fiscal_append_dossier(p_pharmacie uuid,p_actor uuid,p_expected bigint,p_dossier jsonb)
returns bigint language plpgsql security definer set search_path='' as $$
declare v_revision bigint;
begin
 if p_pharmacie is null or p_actor is null or p_expected is null or p_expected<0 or p_dossier is null
   or jsonb_typeof(p_dossier)<>'object' or octet_length(p_dossier::text)>16384 then raise exception 'FISCAL_INVALID_DOSSIER'; end if;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('naxa-fiscal:'||p_pharmacie::text,0));
 select coalesce(max(revision),0) into v_revision from public.naxa_fiscal_dossier_versions where pharmacie_id=p_pharmacie;
 if v_revision<>p_expected then raise exception 'FISCAL_STALE_REVISION'; end if;
 insert into public.naxa_fiscal_dossier_versions(pharmacie_id,revision,actor_id,dossier) values(p_pharmacie,v_revision+1,p_actor,p_dossier);
 return v_revision+1;
end $$;
create function public.naxa_fiscal_register_draft(p_pharmacie uuid,p_vente uuid,p_revision bigint,p_sha text,p_draft jsonb)
returns text language plpgsql security definer set search_path='' as $$
declare existing public.naxa_fiscal_sale_drafts%rowtype;
begin
 if p_pharmacie is null or p_vente is null or p_revision is null or p_sha is null or p_sha !~ '^[a-f0-9]{64}$' or p_draft is null
    or jsonb_typeof(p_draft)<>'object' or octet_length(p_draft::text)>1048576 or p_draft->>'status' is distinct from 'draft_review_required'
    or p_draft->'numberAssigned' is distinct from 'false'::jsonb or p_draft->'dgiCertified' is distinct from 'false'::jsonb
    or p_draft ? 'invoiceNumber' or p_draft ? 'dgiAcknowledgement' then raise exception 'FISCAL_INVALID_DRAFT'; end if;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('naxa-fiscal:'||p_pharmacie::text,0));
 select * into existing from public.naxa_fiscal_sale_drafts where pharmacie_id=p_pharmacie and vente_id=p_vente;
 if found then
   if existing.source_sha256=p_sha and existing.dossier_revision=p_revision and existing.draft=p_draft then return 'already_registered'; end if;
   raise exception 'FISCAL_SOURCE_CONFLICT';
 end if;
 if not exists(select 1 from public.naxa_fiscal_dossier_versions where pharmacie_id=p_pharmacie and revision=p_revision) then raise exception 'FISCAL_DOSSIER_MISSING'; end if;
 insert into public.naxa_fiscal_sale_drafts(pharmacie_id,vente_id,dossier_revision,source_sha256,draft)
 values(p_pharmacie,p_vente,p_revision,p_sha,p_draft);
 return 'registered';
end $$;
revoke all on function public.naxa_fiscal_append_dossier(uuid,uuid,bigint,jsonb),public.naxa_fiscal_register_draft(uuid,uuid,bigint,text,jsonb) from public,anon,authenticated;
grant execute on function public.naxa_fiscal_append_dossier(uuid,uuid,bigint,jsonb),public.naxa_fiscal_register_draft(uuid,uuid,bigint,text,jsonb) to service_role;
commit;
