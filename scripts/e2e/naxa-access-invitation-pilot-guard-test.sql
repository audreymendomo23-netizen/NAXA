\set ON_ERROR_STOP on
\ir naxa-access-invitation-delegated-fixture.sql
\ir naxa-access-invitation-pilot-guard.sql
insert into public.naxa_roles values('agent_accueil',true,true,'PHARMACIE','PROFESSIONNEL');
insert into public.naxa_privileges values('ASSIGN_USER_TO_PHARMACY',true);
insert into public.naxa_architecture_privileges values('HYBRIDE','promoteur','ASSIGN_USER_TO_PHARMACY');
insert into public.naxa_profile_privileges values('00000000-0000-4000-8000-000000000002','00000000-0000-4000-8000-000000000013',null,'ASSIGN_USER_TO_PHARMACY','PHARMACIE',true,null);
insert into private.naxa_invitation_pilot_config(issuer,recipient,site,email,expires_at,key_digest) values
('00000000-0000-4000-8000-000000000002','00000000-0000-4000-8000-000000000003','00000000-0000-4000-8000-000000000013',
 'staff@example.invalid',now()+interval '1 hour',sha256(convert_to(repeat('a',48),'UTF8')));
do $$
declare c private.naxa_invitation_pilot_config; j jsonb; p jsonb; t text; id_ uuid; g uuid;
begin
 if has_function_privilege('authenticated','private.naxa_invitation_command(text,jsonb)','EXECUTE') or
 has_function_privilege('authenticated','private.naxa_invitation_sent(uuid,uuid)','EXECUTE') or
 has_function_privilege('anon','public.naxa_invitation_command(text,jsonb)','EXECUTE') or
 has_function_privilege('service_role','public.naxa_invitation_pilot_attest(uuid,uuid,text)','EXECUTE')
 then raise exception 'forbidden GRANT'; end if;
 select * into c from private.naxa_invitation_pilot_config;
 p:=jsonb_build_object('kind','staff','workspace','pharmacy','establishmentId',c.site,'role','agent_accueil','email',c.email);
 perform set_config('request.jwt.claim.sub',c.issuer::text,true);
 begin perform public.naxa_invitation_command('create',p);raise exception 'fail open OFF';
 exception when insufficient_privilege then null;end;
 update private.naxa_invitation_pilot_config set enabled=true;
 perform set_config('request.jwt.claim.sub','00000000-0000-4000-8000-000000000001',true);
 begin perform public.naxa_invitation_pilot_status();raise exception 'outsider obtained status';
 exception when insufficient_privilege then null;end;
 begin perform public.naxa_invitation_command('create',p);raise exception 'outsider able to issue';
 exception when insufficient_privilege then null;end;
 perform set_config('request.jwt.claim.sub',c.issuer::text,true);
 begin perform public.naxa_invitation_command('create',p||'{"establishmentId":"00000000-0000-4000-8000-000000000014"}');raise exception 'other site';
 exception when insufficient_privilege then null;end;
 update public.profiles set consent_accepted_at=null where id=c.recipient;
 begin perform public.naxa_invitation_command('create',p);raise exception 'ineligible recipient issued';
 exception when insufficient_privilege then null;end;
 update public.profiles set consent_accepted_at=now() where id=c.recipient;
 j:=public.naxa_invitation_command('create',p);
 t:=j#>>'{delivery,token}';id_:=(j#>>'{invitation,id}')::uuid;g:=(j#>>'{delivery,generation}')::uuid;
 if public.naxa_invitation_pilot_status()->>'generation' is distinct from g::text then raise exception 'bad generation';end if;
 begin perform public.naxa_invitation_pilot_attest(id_,g,repeat('b',48));raise exception 'wrong secret';
 exception when insufficient_privilege then null;end;
 if public.naxa_invitation_pilot_attest(id_,gen_random_uuid(),repeat('a',48)) then raise exception 'wrong generation';end if;
 perform set_config('request.jwt.claim.sub',c.recipient::text,true);
 if public.naxa_invitation_pilot_status() ? 'generation' then raise exception 'recipient saw generation';end if;
 begin perform public.naxa_invitation_command('accept',jsonb_build_object('token',t));raise exception 'accepted before proof';
 exception when insufficient_privilege then null;end;
 perform set_config('request.jwt.claim.sub',c.issuer::text,true);
 if not public.naxa_invitation_pilot_attest(id_,g,repeat('a',48)) then raise exception 'proof not recorded';end if;
 update public.naxa_profile_privileges set active=false where privilege_code='ASSIGN_USER_TO_PHARMACY';
 perform set_config('request.jwt.claim.sub',c.recipient::text,true);
 begin perform public.naxa_invitation_command('accept',jsonb_build_object('token',t));raise exception 'revoked grant';
 exception when insufficient_privilege then null;end;
 update public.naxa_profile_privileges set active=true where privilege_code='ASSIGN_USER_TO_PHARMACY';
 if public.naxa_invitation_command('accept',jsonb_build_object('token',t))->>'accepted' is distinct from 'true' then raise exception 'not accepted';end if;
 if public.naxa_invitation_pilot_status() is distinct from '{"status":"accepted","role":"Agent d’accueil"}'::jsonb then raise exception 'missing real assignment';end if;
 begin perform public.naxa_invitation_command('accept',jsonb_build_object('token',t));raise exception 'replay accepted';
 exception when insufficient_privilege then null;end;
 update private.naxa_invitation_pilot_config set enabled=false;
 begin perform public.naxa_invitation_pilot_status();raise exception 'bad disarm';
 exception when insufficient_privilege then null;end;
 raise notice 'PILOT_SQL_GUARD_PASS';
end $$;
