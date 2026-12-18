-- Replay only. Run only against the authorised Replay project, with an empty destination catalogue.
-- Synthetic fixtures; all datastore writes and notifications are rolled back. No operator call.
-- NAXA 261 — runtime de la soumission de règlement : notification Admin avec Promoteur et pharmacies.
-- Base de test uniquement; fixtures, règlement et notifications sont annulés.
begin;
do $submit$
declare
 p uuid:=gen_random_uuid(); a uuid:=gen_random_uuid(); ph uuid:=gen_random_uuid();
 v_conv uuid; v_reg uuid; v_msg text; v_promoter_msg text; v_first jsonb; v_second jsonb; v_due date; v_ref text := 'QA-REF-'||replace(p::text,'-','');
begin
 if exists(select 1 from public.naxa_payment_destinations) then raise exception 'Replay no longer has an empty destination catalog'; end if;
 insert into public.naxa_payment_destinations(canal,beneficiaire,reference_destination,actif) values ('orange_money','DESTINATION FICTIVE QA','237600000001',true);
 set local session_replication_role='replica';
 insert into auth.users(id,instance_id,aud,role,email,encrypted_password,email_confirmed_at,raw_app_meta_data,raw_user_meta_data,created_at,updated_at)
 values
 (p,'00000000-0000-0000-0000-000000000000','authenticated','authenticated','naxa261-p-'||replace(p::text,'-','')||'@example.invalid','x',now(),'{"provider":"email","providers":["email"]}'::jsonb,'{}'::jsonb,now(),now()),
 (a,'00000000-0000-0000-0000-000000000000','authenticated','authenticated','naxa261-a-'||replace(a::text,'-','')||'@example.invalid','x',now(),'{"provider":"email","providers":["email"]}'::jsonb,'{}'::jsonb,now(),now());
 set local session_replication_role='origin';
 insert into public.profiles(id,role,first_name,last_name,actif,age_verified,consent_accepted_at,niveau_interne)
 values(p,'promoteur','Test','Soumission',true,true,now(),1),(a,'admin','Test','Admin',true,true,now(),1);
 insert into public.pharmacies(id,nom,ville,lat,lng,actif,visible_recherche,est_demo)
 values(ph,'Pharmacie test règlement','Yaoundé',0,0,true,false,true);
 insert into public.conventions_promoteurs(promoteur_id,montant_mensuel,date_expiration,statut,architecture_code)
 values(p,30000,current_date+30,'active','PARENTS_AINES_CADETS') returning id into v_conv;
 insert into public.abonnements_promoteurs(promoteur_id,convention_id,montant_mensuel,debut,echeance,statut)
 values(p,v_conv,30000,current_date,current_date+30,'actif');
 insert into public.pharmacie_architectures(pharmacie_id,architecture_code,assigned_by,active,max_responsables,max_caisses)
 values(ph,'PARENTS_AINES_CADETS',p,true,5,5);
 insert into public.promoteur_pharmacies(promoteur_id,pharmacie_id,actif) values(p,ph,true);
 select echeance into strict v_due from public.abonnements_promoteurs where promoteur_id=p;
 select public.promoteur_soumettre_reglement(p,30000,'orange_money',null,'+237690000000',v_ref,now(),
   null,'{}'::jsonb) into v_reg;
 select corps into v_msg from public.notifications where user_id=a and type='abonnement_reglement_a_verifier' order by created_at desc limit 1;
 select corps into v_promoter_msg from public.notifications where user_id=p and type='abonnement_reglement_soumis' order by created_at desc limit 1;
 if v_reg is null then raise exception 'Reglement not created'; end if;
 if v_msg is null or position(v_ref in v_msg)=0 then raise exception 'Admin payment alert missing reference'; end if;
 if v_promoter_msg is null then raise exception 'Promoter submission confirmation missing'; end if;
 if not exists(select 1 from public.abonnement_promoteur_reglements where id=v_reg and promoteur_id=p and statut='en_attente' and numero_recu is null) then raise exception 'Declaration should remain pending without receipt'; end if;
 if (select echeance from public.abonnements_promoteurs where promoteur_id=p) is distinct from v_due then raise exception 'Declaration changed entitlement'; end if;
 v_first := public.admin_confirmer_reglement_promoteur(v_reg,a);
 v_second := public.admin_confirmer_reglement_promoteur(v_reg,a);
 if not (v_first @> '{"deja_confirme":false}' and v_second @> '{"deja_confirme":true}')
 or nullif(v_first->>'numero_recu','') is null or v_first->>'numero_recu' is distinct from v_second->>'numero_recu' then raise exception 'Receipt idempotency failed'; end if;
 if (select count(*) from public.abonnement_promoteur_paiements where reference=v_ref) <> 1 then raise exception 'More or less than one renewal'; end if;
 if not exists(select 1 from public.abonnements_promoteurs where promoteur_id=p and statut='actif' and echeance=(v_first->>'periode_au')::date) then raise exception 'Entitlement not renewed'; end if;
end
$submit$;
rollback;
select 'PILOTE_PAYEUR_ADMIN_RECEIPT_IDEMPOTENCY_PASS_REPLAY_ROLLED_BACK' as resultat;
