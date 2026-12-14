-- Stage 4 non-Auth producers; activate only after verified Cloudflare cutover. No retroactive enqueue.
CREATE OR REPLACE FUNCTION private.naxa_auth_activation_email()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_name text;
begin
  if old.email_confirmed_at is null and new.email_confirmed_at is not null and new.email is not null then
    select nullif(trim(coalesce(p.first_name,'')||' '||coalesce(p.last_name,'')),'')
      into v_name from public.profiles p where p.id=new.id;
    perform private.naxa_queue_email(
      'account-activated:'||new.id::text,'account.activated','client',new.email,
      'NAXA — compte activé',
      'Bonjour'||case when v_name is not null then ' '||v_name else '' end||E',\n\n'
      ||'Votre adresse e-mail est confirmée et votre compte NAXA peut poursuivre son parcours de configuration.'
      ||E'\n\n'||'Connectez-vous depuis https://naxa-plus.naxa-home.workers.dev/ .',
      new.id,jsonb_build_object('user_id',new.id)
    );
  end if;
  return new;
end;
$function$;

CREATE OR REPLACE FUNCTION private.naxa_exam_invite_email_events()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_inviter_email text; v_recipient_email text; v_link text;
begin
  if tg_op='INSERT' then
    v_link := 'https://naxa-plus.naxa-home.workers.dev/invitation/personnel-examen?token='||new.token::text;
    perform private.naxa_queue_email(
      'exam-invite-created:'||new.id::text,'partner.invitation.created','examens',new.email,
      'NAXA — invitation au personnel du centre',
      'Vous êtes invité(e) à rejoindre un centre d''examens sur NAXA.'||E'\n\n'
      ||'Poste : '||new.role_key||E'\n'
      ||'Accepter ou consulter l''invitation : '||v_link||E'\n'
      ||'Cette invitation expire le : '||to_char(new.expires_at at time zone 'Africa/Douala','DD/MM/YYYY HH24:MI')||' (heure du Cameroun).',
      null,jsonb_build_object('invite_id',new.id,'center_id',new.center_id,'role_key',new.role_key,'expires_at',new.expires_at)
    );
    return new;
  end if;
  if old.accepted_at is null and new.accepted_at is not null then
    select lower(email) into v_inviter_email from auth.users where id=new.inviter_id;
    perform private.naxa_queue_email(
      'exam-invite-accepted:'||new.id::text,'partner.invitation.accepted','examens',v_inviter_email,
      'NAXA — invitation au personnel acceptée',
      'Votre invitation au personnel du centre d''examens a été acceptée. Vous pouvez consulter les affectations dans votre espace NAXA.',
      new.inviter_id,jsonb_build_object('invite_id',new.id,'center_id',new.center_id,'accepted_by',new.accepted_by)
    );
  elsif old.revoked_at is null and new.revoked_at is not null then
    perform private.naxa_queue_email(
      'exam-invite-revoked:'||new.id::text,'partner.invitation.revoked','examens',new.email,
      'NAXA — invitation révoquée',
      'L''invitation à rejoindre le centre d''examens a été révoquée. Contactez la structure émettrice pour toute information.',
      null,jsonb_build_object('invite_id',new.id,'center_id',new.center_id)
    );
  end if;
  return new;
end;
$function$;

CREATE OR REPLACE FUNCTION private.naxa_home_agreement_email_events()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_email text;
begin
  if new.status is distinct from old.status and new.status='active' then
    select lower(email) into v_email from auth.users where id=new.professional_user_id;
    perform private.naxa_queue_email(
      'home-agreement-active:'||new.id::text,'partner.agreement.activated','prestations_domicile',v_email,
      'NAXA — convention Prestations à domicile activée',
      'Votre convention Prestations et soins à domicile a été approuvée. Consultez votre espace professionnel NAXA pour vérifier sa durée et les conditions applicables.',
      new.professional_user_id,jsonb_build_object('agreement_id',new.id,'partner_id',new.partner_id,'expires_at',new.expires_at)
    );
  end if;
  return new;
end;
$function$;

CREATE OR REPLACE FUNCTION private.naxa_livreur_invite_email_events()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_inviter_email text; v_link text;
begin
  if tg_op='INSERT' then
    v_link := 'https://naxa-plus.naxa-home.workers.dev/invitation/livreur?token='||new.token::text;
    perform private.naxa_queue_email(
      'livreur-invite-created:'||new.token::text,'partner.invitation.created','livreur',new.email,
      'NAXA — invitation au poste Livreur',
      'Vous êtes invité(e) à rejoindre une pharmacie en qualité de Livreur.'||E'\n\n'
      ||'Accepter ou consulter l''invitation : '||v_link||E'\n'
      ||'Cette invitation expire le : '||to_char(new.expires_at at time zone 'Africa/Douala','DD/MM/YYYY HH24:MI')||' (heure du Cameroun).',
      null,jsonb_build_object('invite_token',new.token,'pharmacie_id',new.pharmacie_id,'expires_at',new.expires_at)
    );
    return new;
  end if;
  if old.accepted_at is null and new.accepted_at is not null then
    select lower(email) into v_inviter_email from auth.users where id=new.inviteur_id;
    perform private.naxa_queue_email(
      'livreur-invite-accepted:'||new.token::text,'partner.invitation.accepted','livreur',v_inviter_email,
      'NAXA — invitation Livreur acceptée',
      'Votre invitation au poste Livreur a été acceptée. Le collaborateur peut désormais accéder à son espace selon les droits actifs.',
      new.inviteur_id,jsonb_build_object('invite_token',new.token,'pharmacie_id',new.pharmacie_id,'accepted_by',new.accepted_by)
    );
  elsif old.revoked_at is null and new.revoked_at is not null then
    perform private.naxa_queue_email(
      'livreur-invite-revoked:'||new.token::text,'partner.invitation.revoked','livreur',new.email,
      'NAXA — invitation Livreur révoquée',
      'L''invitation au poste Livreur a été révoquée. Contactez la pharmacie émettrice pour toute information.',
      null,jsonb_build_object('invite_token',new.token,'pharmacie_id',new.pharmacie_id)
    );
  end if;
  return new;
end;
$function$;

CREATE OR REPLACE FUNCTION private.naxa_partner_dossier_email_events()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_email text; v_universe text; v_label text; v_event text;
begin
  if new.dossier_status is not distinct from old.dossier_status then return new; end if;
  if new.dossier_status not in ('validated','rejected','refused') then return new; end if;
  select lower(u.email) into v_email
  from auth.users u where u.id=new.promoteur_id;
  v_universe:=case new.universe_slug
    when 'parapharmacie' then 'parapharmacie'
    when 'examens' then 'examens'
    when 'prestations' then 'prestations_domicile'
    when 'aide' then 'aide'
    else 'promoteur' end;
  v_label:=case new.universe_slug
    when 'parapharmacie' then 'Parapharmacie'
    when 'examens' then 'Examens médicaux'
    when 'prestations' then 'Prestations et soins à domicile'
    when 'aide' then 'Aide'
    else 'Partenaire' end;
  v_event:=case when new.dossier_status='validated' then 'partner.dossier.validated' else 'partner.dossier.rejected' end;
  perform private.naxa_queue_email(
    'partner-dossier:'||new.partner_id::text||':'||new.dossier_status,
    v_event,v_universe,v_email,
    case when new.dossier_status='validated' then 'NAXA — dossier '||v_label||' validé'
      else 'NAXA — décision sur votre dossier '||v_label end,
    case when new.dossier_status='validated'
      then 'Votre dossier '||v_label||' a été validé. Vous pouvez consulter votre espace professionnel NAXA et vérifier les conditions d''accès et d''abonnement applicables à cette structure.'
      else 'Votre dossier '||v_label||' n''a pas été validé. Connectez-vous à votre espace NAXA pour consulter la décision et les informations communiquées par l''administration.' end,
    new.promoteur_id,jsonb_build_object('partner_id',new.partner_id,'universe_slug',new.universe_slug,'status',new.dossier_status)
  );
  return new;
end;
$function$;

CREATE OR REPLACE FUNCTION private.naxa_queue_email(p_event_key text, p_event_type text, p_universe text, p_email text, p_subject text, p_body text, p_user_id uuid DEFAULT NULL::uuid, p_metadata jsonb DEFAULT '{}'::jsonb)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_id uuid; v_email text:=lower(trim(coalesce(p_email,'')));
begin
  if v_email !~ '^[^[:space:]@]+@[^[:space:]@]+[.][^[:space:]@]+$'
     or length(v_email) not between 6 and 254 or p_event_key is null
     or p_event_key !~ '^[a-zA-Z0-9_.:-]{8,180}$'
     or p_subject is null or length(trim(p_subject)) not between 1 and 180
     or p_body is null or length(trim(p_body)) not between 1 and 10000 then
    return null;
  end if;
  insert into private.email_delivery_outbox(
    event_key,event_type,universe,recipient_email,recipient_user_id,subject,text_body,metadata
  ) values (
    p_event_key,p_event_type,p_universe,v_email,p_user_id,trim(p_subject),p_body,coalesce(p_metadata,'{}'::jsonb)
  ) on conflict(event_key) do update set event_key=excluded.event_key
  returning id into v_id;
  return v_id;
end;
$function$;

revoke all on function private.naxa_queue_email(text,text,text,text,text,text,uuid,jsonb) from public,anon,authenticated,service_role;
revoke all on function private.naxa_exam_invite_email_events() from public,anon,authenticated,service_role;
revoke all on function private.naxa_livreur_invite_email_events() from public,anon,authenticated,service_role;
revoke all on function private.naxa_partner_dossier_email_events() from public,anon,authenticated,service_role;
revoke all on function private.naxa_home_agreement_email_events() from public,anon,authenticated,service_role;
revoke all on function private.naxa_auth_activation_email() from public,anon,authenticated,service_role;
create trigger trg_naxa_exam_invite_email_events after insert or update of accepted_at,revoked_at on public.exam_staff_invites for each row execute function private.naxa_exam_invite_email_events();
alter table public.exam_staff_invites disable trigger trg_naxa_exam_invite_email_events;
create trigger trg_naxa_livreur_invite_email_events after insert or update of accepted_at,revoked_at on public.naxa_livreur_invites for each row execute function private.naxa_livreur_invite_email_events();
alter table public.naxa_livreur_invites disable trigger trg_naxa_livreur_invite_email_events;
create trigger trg_naxa_partner_dossier_email_events after update of dossier_status on public.admin_partner_dossiers for each row execute function private.naxa_partner_dossier_email_events();
alter table public.admin_partner_dossiers disable trigger trg_naxa_partner_dossier_email_events;
create trigger trg_naxa_home_agreement_email_events after update of status on public.partner_independent_agreements for each row execute function private.naxa_home_agreement_email_events();
alter table public.partner_independent_agreements disable trigger trg_naxa_home_agreement_email_events;
