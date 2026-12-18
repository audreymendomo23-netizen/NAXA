-- Replay qualification after naxa_dsf_workbooks.sql. No existing rows rewritten.
begin;
create function public.naxa_dsf_arithmetic_guard() returns trigger
language plpgsql security invoker set search_path='' as $guard$
declare entry jsonb; pair jsonb;
begin
 if new.sealed and not exists(
  select 1 from public.naxa_dsf_workbook_imports i
  where i.id=new.import_id and i.pharmacie_id=new.pharmacie_id and i.sha256=new.sha256
    and i.metadata @> '{"arithmetic":{"mismatch":0},"statementChecks":{"mismatch":0},"reconciliation":{"mismatch":0}}'::jsonb
 ) then raise exception 'DSF_WORKBOOK_REVIEW_REQUIRED' using errcode='23514'; end if;
 for entry in select value from jsonb_array_elements(new.decisions) loop
  if not (entry ? 'amounts') then continue; end if;
  pair:=entry->'amounts';
  if entry->>'decision' is distinct from 'applicable'
    or jsonb_typeof(pair->'annex') is distinct from 'string'
    or jsonb_typeof(pair->'ledger') is distinct from 'string'
    or jsonb_typeof(pair->'difference') is distinct from 'string'
    or (pair->>'annex') !~ '^(0|-?[1-9][0-9]{0,14})$'
    or (pair->>'ledger') !~ '^(0|-?[1-9][0-9]{0,14})$'
  then raise exception 'DSF_ANNEX_INVALID' using errcode='23514'; end if;
  if pair->>'difference' is distinct from ((pair->>'annex')::bigint-(pair->>'ledger')::bigint)::text
     or (new.sealed and pair->>'difference'<>'0')
  then raise exception 'DSF_ANNEX_MISMATCH' using errcode='23514'; end if;
 end loop;
 return new;
end $guard$;
revoke all on function public.naxa_dsf_arithmetic_guard() from public,anon,authenticated,service_role;
create trigger naxa_dsf_amounts_check before insert on public.naxa_dsf_annex_revisions
for each row execute function public.naxa_dsf_arithmetic_guard();
commit;
