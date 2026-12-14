-- Immutable inventory-completion snapshot distinct from opening service, never inferred from zero rows.
alter table private.naxa_service_reports drop constraint naxa_service_reports_source_kind_check;
alter table private.naxa_service_reports add constraint naxa_service_reports_source_kind_check check(source_kind in ('pharmacien','comptable','stock','caisse','attendance','stock_inventory'));
create function private.naxa_stock_opening_report(p_session uuid)
returns void language plpgsql security definer set search_path='' as $$
declare s public.stock_service_sessions%rowtype; m jsonb; n int; missing int; rid uuid; recipient uuid; nid uuid;
begin
 select * into s from public.stock_service_sessions where id=p_session for update;
 if not found or s.status<>'open' then return; end if;
 select count(*),count(*) filter(where counted_quantity is null),jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null),'inventaire_ouverture','termine')
 into n,missing,m from public.stock_service_inventory_counts where session_id=p_session and phase='opening';
 if n=0 or missing<>0 then return; end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics)
 values('stock_inventory',s.id,'opening',s.pharmacie_id,s.gestionnaire_id,s.opened_at,clock_timestamp(),m)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return; end if;
 for recipient in select private.naxa_service_report_targets(s.pharmacie_id,s.gestionnaire_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_opening','Inventaire de prise de service terminé','Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients(report_id,recipient_id,notification_id) values(rid,recipient,nid);
 end loop;
end $$;
revoke all on function private.naxa_stock_opening_report(uuid) from public,anon,authenticated;
CREATE OR REPLACE FUNCTION public.stock_service_record_count(p_session uuid, p_phase text, p_counts jsonb)
 RETURNS integer
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_session public.stock_service_sessions%rowtype; it jsonb; v_product uuid; v_count integer; v_expected integer; v_written integer:=0;
begin
  if auth.uid() is null then raise exception 'Connexion requise'; end if;
  if p_phase not in ('opening','closing') then raise exception 'Phase d’inventaire invalide'; end if;
  if jsonb_typeof(p_counts)<>'array' or jsonb_array_length(p_counts)>5000 then
    raise exception 'Liste de comptage invalide';
  end if;

  select * into v_session from public.stock_service_sessions where id=p_session for update;
  if not found then raise exception 'Session introuvable'; end if;
  if not (private.is_admin() or private.naxa_scope_allows(auth.uid(),v_session.pharmacie_id,'PHARMACIE')
    or public.naxa_has_active_professional_assignment(auth.uid(),v_session.pharmacie_id,'gestionnaire_stock')
    or public.naxa_has_active_professional_assignment(auth.uid(),v_session.pharmacie_id,'magasinier')) then
    raise exception 'Affectation Stock absente ou expirée pour cette pharmacie';
  end if;
  if v_session.gestionnaire_id<>auth.uid() and not private.is_admin() then
    raise exception 'Seul le gestionnaire responsable peut saisir cet inventaire';
  end if;
  if v_session.status<>'open' then raise exception 'Session de service déjà clôturée'; end if;
  if p_phase='closing' and exists(select 1 from public.stock_service_inventory_counts
    where session_id=p_session and phase='opening' and counted_quantity is null) then
    raise exception 'Terminez d’abord le comptage de prise de service';
  end if;

  for it in select value from jsonb_array_elements(p_counts) loop
    v_product := (it->>'produit_id')::uuid;
    v_count := (it->>'quantite_comptee')::integer;
    if v_count is null or v_count<0 then raise exception 'Quantité comptée invalide'; end if;

    select c.expected_quantity into v_expected
    from public.stock_service_inventory_counts c
    where c.session_id=p_session and c.phase=p_phase and c.produit_id=v_product
    for update;

    if not found then
      if not exists(select 1 from public.stocks s
        where s.pharmacie_id=v_session.pharmacie_id and s.produit_id=v_product) then
        raise exception 'Produit hors stock de cette pharmacie';
      end if;
      select greatest(s.quantite,0) into v_expected from public.stocks s
        where s.pharmacie_id=v_session.pharmacie_id and s.produit_id=v_product;
      insert into public.stock_service_inventory_counts(session_id,phase,produit_id,expected_quantity,counted_quantity,counted_by,counted_at)
      values(p_session,p_phase,v_product,v_expected,v_count,auth.uid(),now());
    else
      update public.stock_service_inventory_counts
        set counted_quantity=v_count,counted_by=auth.uid(),counted_at=now()
        where session_id=p_session and phase=p_phase and produit_id=v_product;
    end if;
    v_written:=v_written+1;
  end loop;
  if p_phase='opening' and v_written>0 then perform private.naxa_stock_opening_report(p_session); end if;
  return v_written;
end;
$function$
;
create or replace function private.naxa_capture_service_report()
returns trigger language plpgsql security definer set search_path=''
as $$
declare r jsonb:=to_jsonb(new); prev jsonb; k text; phase text; sid uuid; ph uuid; owner_id uuid;
 started timestamptz; finished timestamptz; old_finished timestamptz; event_at timestamptz;
 metrics jsonb:='{}'; rid uuid; recipient uuid; nid uuid; label text; count_phase text; sk text:='pharmacy'; scope uuid;
begin
 if tg_op='UPDATE' then prev:=to_jsonb(old); end if;
 sid:=(r->>'id')::uuid;
 case tg_table_name
 when 'pharmacien_service_sessions' then k:='pharmacien'; owner_id:=(r->>'pharmacien_id')::uuid;
 when 'comptable_service_sessions' then k:='comptable'; owner_id:=(r->>'comptable_id')::uuid;
 when 'stock_service_sessions' then k:='stock'; owner_id:=(r->>'gestionnaire_id')::uuid;
 when 'caisses_sessions' then k:='caisse'; owner_id:=(r->>'ouvert_par')::uuid;
 when 'naxa_personal_attendance' then k:='attendance'; owner_id:=(r->>'owner_id')::uuid;
 else raise exception 'Unsupported service source';
 end case;
 if k='caisse' then
   select c.pharmacie_id into ph from public.caisses c where c.id=(r->>'caisse_id')::uuid;
   started:=(r->>'ouvert_at')::timestamptz; finished:=(r->>'cloture_at')::timestamptz;
   old_finished:=(prev->>'cloture_at')::timestamptz;
 elsif k='stock' then
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'opened_at')::timestamptz;
   finished:=(r->>'closed_at')::timestamptz; old_finished:=(prev->>'closed_at')::timestamptz;
 else
   ph:=(r->>'pharmacie_id')::uuid; started:=(r->>'started_at')::timestamptz;
   finished:=(r->>'ended_at')::timestamptz; old_finished:=(prev->>'ended_at')::timestamptz;
 end if;
 if tg_op='INSERT' and finished is null then phase:='opening'; event_at:=started;
 elsif tg_op='UPDATE' and old_finished is null and finished is not null then phase:='closing'; event_at:=finished;
 else return new; end if;
 if k='attendance' then sk:=coalesce(r->>'scope_kind','pharmacy'); scope:=(r->>'scope_id')::uuid; end if;
 if (sk='pharmacy' and ph is null) or (sk<>'pharmacy' and scope is null) or owner_id is null or started is null then raise exception 'Incomplete service source'; end if;
 if phase='closing' then metrics:=jsonb_build_object('duree_minutes',greatest(0,floor(extract(epoch from (finished-started))/60))); end if;
 if k='attendance' then
   metrics:=metrics||jsonb_build_object('poste',r->>'role_code');
   if phase='closing' then
     metrics:=metrics||(select jsonb_build_object('pauses_count',count(*),'pauses_minutes',coalesce(floor(sum(extract(epoch from (least(coalesce(b.ended_at,finished),finished)-b.started_at)))/60),0)) from private.naxa_attendance_breaks b where b.session_id=sid);
   end if;
 end if;
 -- Site-wide technical signals, never evidence about individual behaviour.
 if phase='closing' and sk='pharmacy' and k='attendance' and r->>'role_code'='responsable' and exists(select 1 from public.naxa_security_installations i where i.pharmacie_id=ph and i.status='pilot_active' and i.legal_review_status='approved' and i.privacy_notice_status='approved') then
   metrics:=metrics||(select jsonb_build_object('security_signals_site',count(*),'security_pending_site',count(*) filter(where ev.status in ('new','acknowledged','in_review')))
     from public.naxa_security_events ev where ev.pharmacie_id=ph and ev.detected_at>=started and ev.detected_at<=finished and ev.status<>'false_positive');
 end if;
 if k='caisse' then
   metrics:=metrics||jsonb_build_object('fond_initial_fcfa',r->'fond_initial');
   if phase='closing' then metrics:=metrics||jsonb_build_object('total_theorique_fcfa',r->'total_theorique','total_compte_fcfa',r->'total_compte','ecart_fcfa',r->'ecart'); end if;
 elsif k='stock' then
   if phase='opening' then metrics:=metrics||jsonb_build_object('inventaire_ouverture','a_realiser');
   else
     count_phase:='closing';
     metrics:=metrics||(select jsonb_build_object('references_comptees',count(*) filter(where counted_quantity is not null),
       'references_en_ecart',count(*) filter(where variance<>0),'references_non_comptees',count(*) filter(where counted_quantity is null))
       from public.stock_service_inventory_counts where session_id=sid and stock_service_inventory_counts.phase=count_phase);
   end if;
 end if;
 insert into private.naxa_service_reports(source_kind,source_id,phase,pharmacie_id,owner_id,started_at,occurred_at,metrics,scope_kind,scope_id)
 values(k,sid,phase,ph,owner_id,started,event_at,metrics,sk,scope)
 on conflict on constraint naxa_service_report_event_unique do nothing returning id into rid;
 if rid is null then return new; end if;
 label:=case when k='caisse' then case when phase='opening' then 'Ouverture de caisse' else 'Clôture de caisse' end
             else case when phase='opening' then 'Prise de service' else 'Fin de service' end end;
 for recipient in select private.naxa_service_scoped_targets(sk,ph,scope,owner_id) loop
   insert into public.notifications(user_id,type,titre,corps,related_entity_id)
   values(recipient,'naxa_service_'||phase,label,'Un rapport de service est disponible dans NAXA+.',rid) returning id into nid;
   insert into private.naxa_service_report_recipients(report_id,recipient_id,notification_id) values(rid,recipient,nid);
 end loop;
 return new;
end;
$$;




