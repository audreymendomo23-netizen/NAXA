-- Isolated database only. Run after applying public.caisse_decaisser.
do $test$
declare
  actor uuid:='a1111111-1111-4111-8111-111111111111';
  second_actor uuid:='a2222222-2222-4222-8222-222222222222';
  cash_session uuid:='a3333333-3333-4333-8333-333333333333';
  site uuid:='a4444444-4444-4444-8444-444444444444';
  valid_grant uuid:='a5555555-5555-4555-8555-555555555555';
  expired_grant uuid:='a6666666-6666-4666-8666-666666666666';
  missing_grant uuid:='a7777777-7777-4777-8777-777777777777';
  candidate uuid;
  entry uuid;
  refusal boolean;
begin
  perform set_config('request.jwt.claim.sub',actor::text,true);
  foreach candidate in array array[null::uuid,missing_grant,expired_grant] loop
    refusal:=false;
    begin
      perform public.caisse_decaisser(cash_session,2500,'depense','Achat fictif','TEST-A3',candidate);
    exception when raise_exception then
      refusal:=sqlerrm like 'Autorisation de décaissement absente%';
    end;
    if not refusal then raise exception 'Refus attendu pour grant absent ou expiré'; end if;
  end loop;
  perform set_config('request.jwt.claim.sub',second_actor::text,true);
  refusal:=false;
  begin
    perform public.caisse_decaisser(cash_session,2500,'depense','Achat fictif','TEST-A3',valid_grant);
  exception when raise_exception then
    refusal:=sqlerrm like 'Autorisation de décaissement absente%';
  end;
  if not refusal then raise exception 'Refus attendu pour compte différent'; end if;
  if exists(select from public.caisse_decaissements where caisse_session_id=cash_session) then raise exception 'Un refus a créé une écriture'; end if;
  perform set_config('request.jwt.claim.sub',actor::text,true);
  entry:=public.caisse_decaisser(cash_session,2500,'depense','Achat fictif','TEST-A3',valid_grant);
  if entry is null or not exists(select from public.caisse_decaissements where id=entry and caisse_session_id=cash_session
    and pharmacie_id=site and created_by=actor and montant=2500 and categorie='depense'
    and motif='Achat fictif' and justificatif_ref='TEST-A3') then raise exception 'Relecture durable invalide'; end if;
  refusal:=false;
  begin
    perform public.caisse_decaisser(cash_session,2500,'depense','Achat fictif','TEST-A3',valid_grant);
  exception when raise_exception then
    refusal:=sqlerrm like 'Autorisation de décaissement absente%';
  end;
  if not refusal or (select count(*) from public.caisse_decaissements where caisse_session_id=cash_session)<>1 then
    raise exception 'La seconde utilisation du grant aurait dû être rejetée';
  end if;
end
$test$;
