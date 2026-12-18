-- Candidate: one consistent, user-RLS annual accounting snapshot.
-- No new financial rule, no privilege escalation, no source writes.
begin;
create function public.naxa_dsf_accounting_snapshot(p_pharmacie uuid,p_year integer)
returns jsonb language plpgsql stable security invoker set search_path='' as $fn$
declare result jsonb;
begin
 if p_year is null or p_year not between 2000 and 2100 then raise exception 'DSF_YEAR_INVALID' using errcode='22023';end if;
 if p_pharmacie is null or public.naxa_active_role_pharmacy() is distinct from p_pharmacie or public.compta_scope_autorise(p_pharmacie) is distinct from true or public.compta_ecriture_autorisee(p_pharmacie) is distinct from true then
  raise exception 'DSF_ACCOUNTING_ACCESS_DENIED' using errcode='42501';
 end if;
 with years as (select generate_series(p_year-2,p_year) as y),
 entries as materialized (
  select e.id,extract(year from e.date_ecriture)::integer as y
  from public.compta_ecriture e where e.pharmacie_id=p_pharmacie and e.date_ecriture>=make_date(p_year-2,1,1) and e.date_ecriture<make_date(p_year+1,1,1)
 ),
 lines as materialized (
  select e.y,e.id as entry_id,l.compte_id,l.debit_fcfa,l.credit_fcfa,a.code,a.statut
  from entries e join public.compta_ligne l on l.ecriture_id=e.id and l.pharmacie_id=p_pharmacie
  left join public.compta_plan_comptable a on a.id=l.compte_id and a.pharmacie_id=p_pharmacie
 ),
 entry_checks as (
  select e.y,e.id,count(l.entry_id) as n,coalesce(sum(l.debit_fcfa),0) as d,coalesce(sum(l.credit_fcfa),0) as c,
   count(*) filter(where l.entry_id is not null and (l.code is null or l.statut is distinct from 'valide' or l.debit_fcfa<0 or l.credit_fcfa<0 or (l.debit_fcfa>0)=(l.credit_fcfa>0))) as invalid
  from entries e left join lines l on l.entry_id=e.id group by e.y,e.id
 ),
 entry_totals as (
  select y,count(*) as n,sum(d) as d,sum(c) as c,count(*) filter(where n<2 or d<=0 or d<>c or invalid>0) as invalid from entry_checks group by y
 ),
 account_totals as (
  select y,compte_id,code,sum(debit_fcfa) as d,sum(credit_fcfa) as c from lines group by y,compte_id,code
 ),
 accounts as (
  select y,count(*) as n,jsonb_agg(jsonb_build_object('accountId',compte_id,'code',code,'debitFcfa',d::text,'creditFcfa',c::text) order by code,compte_id) as rows from account_totals group by y
 ),
 event_totals as (
  select extract(year from date_evenement at time zone 'Africa/Douala')::integer as y,count(*) filter(where statut is distinct from 'traite') as pending
  from public.compta_evenement where pharmacie_id=p_pharmacie and date_evenement>=make_timestamptz(p_year-2,1,1,0,0,0,'Africa/Douala') and date_evenement<make_timestamptz(p_year+1,1,1,0,0,0,'Africa/Douala') group by 1
 )
 select jsonb_build_object('pharmacy',p_pharmacie,'year',p_year,'years',jsonb_agg(jsonb_build_object(
  'year',y.y,'entryCount',coalesce(e.n,0),'invalidEntries',coalesce(e.invalid,0),'totalDebitFcfa',coalesce(e.d,0)::text,'totalCreditFcfa',coalesce(e.c,0)::text,'pendingEvents',coalesce(v.pending,0),
  'accounts',coalesce(a.rows,'[]'::jsonb),
  'closureControls',coalesce((select jsonb_agg(jsonb_build_object('periodId',p.id,'code',c.controle_code,'status',c.statut,'reference',c.reference_preuve,'reason',c.motif,'actor',c.controle_par,'checkedAt',c.controle_le) order by p.id,c.controle_code)
   from public.compta_periodes p join public.compta_controles_cloture c on c.periode_id=p.id and c.pharmacie_id=p.pharmacie_id
   where p.pharmacie_id=p_pharmacie and p.date_fin=make_date(y.y,12,31) and p.date_debut>=make_date(y.y,1,1) and p.statut='cloturee'),'[]'::jsonb),
  'periods',coalesce((select jsonb_agg(jsonb_build_object('id',p.id,'date_debut',p.date_debut,'date_fin',p.date_fin,'statut',p.statut) order by p.date_debut,p.id) from public.compta_periodes p where p.pharmacie_id=p_pharmacie and p.date_debut<=make_date(y.y,12,31) and p.date_fin>=make_date(y.y,1,1)),'[]'::jsonb)
 ) order by y.y desc)) into result
 from years y left join entry_totals e on e.y=y.y left join accounts a on a.y=y.y left join event_totals v on v.y=y.y;
 if octet_length(result::text)>2097152 then raise exception 'DSF_SNAPSHOT_TOO_LARGE' using errcode='54000';end if;
 return result;
end
$fn$;
revoke all on function public.naxa_dsf_accounting_snapshot(uuid,integer) from public,anon,authenticated,service_role;
grant execute on function public.naxa_dsf_accounting_snapshot(uuid,integer) to authenticated;
alter table public.naxa_dsf_preparations add column accounting_snapshot jsonb
 check(accounting_snapshot is null or (jsonb_typeof(accounting_snapshot)='object' and octet_length(accounting_snapshot::text)<=2097152));
commit;
