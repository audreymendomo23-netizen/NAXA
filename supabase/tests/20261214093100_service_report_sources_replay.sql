-- Replay uniquement : exercices des sources de sessions, sans transmission externe.
begin;
do $qa$
declare u uuid; ph uuid; sid uuid; till uuid; k text; n integer; expected uuid[]; actual uuid[];
begin
 foreach k in array array['pharmacien','stock','caisse'] loop
  sid:=gen_random_uuid(); u:=null; ph:=null; till:=null;
  if k='pharmacien' then
   select p.id,p.pharmacie_id into u,ph from public.profiles p join public.pharmacies f on f.id=p.pharmacie_id where p.actif and f.actif and p.fonction_interne='pharmacien' and not exists(select 1 from public.pharmacien_service_sessions s where s.pharmacien_id=p.id and s.ended_at is null) limit 1;
   if u is null then raise exception 'Missing pharmacist fixture'; end if;
   insert into public.pharmacien_service_sessions(id,pharmacie_id,pharmacien_id,started_at) values(sid,ph,u,now()-interval '1 hour');
   update public.pharmacien_service_sessions set ended_at=now() where id=sid;
  elsif k='stock' then
   select p.id,p.pharmacie_id into u,ph from public.profiles p join public.pharmacies f on f.id=p.pharmacie_id where p.actif and f.actif and p.fonction_interne in ('gestionnaire_stock','magasinier') and not exists(select 1 from public.stock_service_sessions s where s.gestionnaire_id=p.id and s.status='open') limit 1;
   if u is null then raise exception 'Missing stock fixture'; end if;
   insert into public.stock_service_sessions(id,pharmacie_id,gestionnaire_id,opened_at) values(sid,ph,u,now()-interval '1 hour');
   update public.stock_service_sessions set closed_at=now(),status='closed' where id=sid;
  else
   select p.id,c.pharmacie_id,c.id into u,ph,till from public.caisses c join public.profiles p on p.pharmacie_id=c.pharmacie_id where c.actif and p.actif and p.fonction_interne='caisse' and not exists(select 1 from public.caisses_sessions s where s.caisse_id=c.id and s.cloture_at is null) limit 1;
   if u is null then raise exception 'Missing cashier fixture'; end if;
   perform set_config('request.jwt.claim.sub',u::text,true);
   insert into public.caisses_sessions(id,caisse_id,ouvert_par,ouvert_at,fond_initial) values(sid,till,u,now()-interval '1 hour',1000);
   update public.caisses_sessions set cloture_at=now(),cloture_par=u,total_theorique=1000,total_compte=1000,ecart=0 where id=sid;
  end if;
  select count(*) into n from private.naxa_service_reports where source_id=sid and source_kind=k;
  if n<>2 then raise exception 'Missing reports for %',k; end if;
  select coalesce(array_agg(x order by x),array[]::uuid[]) into expected from private.naxa_service_report_targets(ph,u) x;
  select coalesce(array_agg(rr.recipient_id order by rr.recipient_id),array[]::uuid[]) into actual from private.naxa_service_report_recipients rr join private.naxa_service_reports sr on sr.id=rr.report_id where sr.source_id=sid and sr.phase='closing';
  if actual<>expected or not u=any(actual) then raise exception 'Recipient mismatch for %',k; end if;
  if exists(select 1 from public.naxa_professional_assignments a join public.profiles p on p.id=a.profile_id and p.actif where a.pharmacie_id=ph and a.role_code='responsable' and a.statut='active' and a.commence_at<=now() and (a.expire_at is null or a.expire_at>now()) and not a.profile_id=any(actual)) then raise exception 'Missing responsible assignment'; end if;
 end loop;
end $qa$;
select 'PASS' as sources_service_replay;
rollback;
