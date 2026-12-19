\set ON_ERROR_STOP on
alter table public.naxa_delivery_payment_confirmations
 add column client_id uuid, add column pharmacie_id uuid, add column confirmation_status text,
 add column receipt_number text, add column amount_fcfa integer, add column confirmed_at timestamptz;
create table public.naxa_delivery_payment_intents(reservation_id uuid);
\ir naxa_delivery_authorization_web_pilot.sql
do $$
declare
 payer uuid:='11111111-1111-4111-8111-111111111111';
 receiver uuid:='22222222-2222-4222-8222-222222222222';
 outsider uuid:='33333333-3333-4333-8333-333333333333';
 site uuid:='44444444-4444-4444-8444-444444444444';
 unrelated uuid:='44444444-4444-4444-8444-444444444445';
 dossier uuid:='55555555-5555-4555-8555-555555555555';
 legacy uuid:='55555555-5555-4555-8555-555555555556';
 race uuid:='55555555-5555-4555-8555-555555555557';
 other_race uuid:='55555555-5555-4555-8555-555555555558';
 method uuid:='66666666-6666-4666-8666-666666666666';
 doc jsonb;
 ticket text;
 req uuid;
 denied int:=0;
begin
 insert into auth.users values(payer,now()),(receiver,now()),(outsider,now());
 insert into public.profiles values(payer,true,true,'client',null),(receiver,true,true,'gestionnaire_stock',site),(outsider,true,true,'gestionnaire_stock',unrelated);
 insert into public.pharmacies values(site,true,null),(unrelated,true,null);
 insert into public.reservations
 select d,'commande',payer,site,'acceptee',now(),now()+interval '48 hours','a_verifier',5000,1000
 from unnest(array[dossier,legacy,race,other_race]) d;
 insert into public.naxa_merchant_payment_destinations values(method,site,null,true,'orange_money','Qualification uniquement','999999');
 insert into public.naxa_delivery_payment_intents values(legacy);
 begin insert into naxa_delivery_authorization_pilot.web_enrolment(reservation_id) values(legacy);
 exception when object_not_in_prerequisite_state then denied:=denied+1; end;
 insert into naxa_delivery_authorization_pilot.web_enrolment(reservation_id) values(dossier);
 begin insert into public.naxa_delivery_payment_intents values(dossier);
 exception when object_not_in_prerequisite_state then denied:=denied+1; end;
 begin insert into public.naxa_delivery_payment_records values(dossier);
 exception when object_not_in_prerequisite_state then denied:=denied+1; end;
 perform set_config('test.actor',payer::text,true);
 assert (public.naxa_delivery_authorization_web_pilot('read',legacy)->>'eligible')::boolean=false;
 doc:=public.naxa_delivery_authorization_web_pilot('request',dossier);
 req:=(doc#>>'{state,id}')::uuid;
 assert doc#>>'{state,status}'='pending_approval' and not((doc->'state')?'ticket_code');
 perform set_config('test.actor',outsider::text,true);
 assert jsonb_array_length(public.naxa_delivery_authorization_web_pilot('queue')->'queue')=0;
 begin perform public.naxa_delivery_authorization_web_pilot('approve',dossier,jsonb_build_object('revision',1,'method',method));
 exception when insufficient_privilege then denied:=denied+1; end;
 perform set_config('test.actor',receiver::text,true);
 assert jsonb_array_length(public.naxa_delivery_authorization_web_pilot('queue')->'queue')=1;
 doc:=public.naxa_delivery_authorization_web_pilot('approve',dossier,jsonb_build_object('revision',1,'method',method));
 assert doc#>>'{state,status}'='ready_to_pay' and not((doc->'state')?'instructions');
 ticket:=doc#>>'{state,ticket_code}';
 perform set_config('test.actor',payer::text,true);
 doc:=public.naxa_delivery_authorization_web_pilot('ticket',null,jsonb_build_object('ticket',ticket));
 assert doc#>>'{state,instructions,operator}'='orange_money';
 -- Move the stored qualification clock window back rather than sleep ten minutes.
 update naxa_delivery_authorization_pilot.windows set approved_at=now()-interval '20 min',pay_by=now()-interval '10 min' where request_id=req;
 assert public.naxa_delivery_authorization_web_pilot('read',dossier)#>>'{state,status}'='expired';
 begin perform public.naxa_delivery_authorization_web_pilot('reauthorize',dossier,'{"revision":2}');
 exception when invalid_parameter_value then denied:=denied+1; end;
 begin perform public.naxa_delivery_authorization_web_pilot('reauthorize',dossier,'{"revision":2,"no_debit":"true"}');
 exception when invalid_parameter_value then denied:=denied+1; end;
 doc:=public.naxa_delivery_authorization_web_pilot('reauthorize',dossier,'{"revision":2,"no_debit":true}');
 assert doc#>>'{state,ticket_code}'=ticket;
 perform set_config('test.actor',receiver::text,true);
 perform public.naxa_delivery_authorization_web_pilot('approve',dossier,jsonb_build_object('revision',3,'method',method));
 perform set_config('test.actor',payer::text,true);
 doc:=public.naxa_delivery_authorization_web_pilot('declare',dossier,
   jsonb_build_object('operator','orange_money','reference','FICTIVE','occurred_at',now()-interval '24 hours'));
 assert doc#>>'{state,status}'='needs_review' and doc->'receipt'='null'::jsonb;
 doc:=public.naxa_delivery_authorization_web_pilot('claim',dossier,'{"reason":"not_confirmed","note":"Qualification"}');
 assert (doc->>'claim_open')::boolean and doc->'receipt'='null'::jsonb;
 assert (select paiement_statut from public.reservations where id=dossier)='a_verifier';
 begin perform public.naxa_delivery_authorization_web_pilot('reauthorize',dossier,'{"revision":5,"no_debit":true}');
 exception when invalid_parameter_value then denied:=denied+1; end;
 assert denied=7;
 assert not has_schema_privilege('authenticated','naxa_delivery_authorization_pilot','USAGE');
 assert not has_function_privilege('anon','public.naxa_delivery_authorization_web_pilot(text,uuid,jsonb)','EXECUTE');
 raise notice 'NAXA_WEB_PILOT_POSITIVE_DENIALS_PASS';
end $$;
