begin;
do $qa$
declare p record; st jsonb; sid uuid; other_user uuid; n integer; cases integer:=0; denied boolean;
begin
 select id into other_user from public.profiles where actif and private.naxa_business_function(id)='client' limit 1;
 if other_user is null then raise exception 'Missing client fixture'; end if;
 for p in select id,private.naxa_business_function(id) as role_code from public.profiles where actif and private.naxa_business_function(id) in ('responsable','caisse','livreur','pharmacien_assistant') loop
  perform set_config('request.jwt.claim.sub',p.id::text,true);
  st:=public.naxa_personal_attendance_state();
  if st->>'eligible' is distinct from 'true' then raise exception 'Missing eligibility for %',p.role_code; end if;
  sid:=public.naxa_personal_attendance_start();
  if public.naxa_personal_attendance_state()->>'open_id' is distinct from sid::text then raise exception 'State mismatch'; end if;
  denied:=false;
  begin perform public.naxa_personal_attendance_start(); exception when others then denied:=true; end;
  if not denied then raise exception 'Duplicate start permitted'; end if;
  perform set_config('request.jwt.claim.sub',other_user::text,true);
  if public.naxa_personal_attendance_state() is not null then raise exception 'Patient has attendance'; end if;
  denied:=false;
  begin perform public.naxa_personal_attendance_end(sid); exception when others then denied:=true; end;
  if not denied then raise exception 'Cross owner close allowed'; end if;
  denied:=false;
  begin perform public.naxa_personal_attendance_start(); exception when others then denied:=true; end;
  if not denied then raise exception 'Patient start permitted'; end if;
  perform set_config('request.jwt.claim.sub',p.id::text,true);
  if not public.naxa_personal_attendance_end(sid) then raise exception 'Close failed'; end if;
  select count(*) into n from private.naxa_service_reports where source_kind='attendance' and source_id=sid and metrics->>'poste'=p.role_code;
  if n<>2 then raise exception 'Missing event reports for %',p.role_code; end if;
  denied:=false;
  begin perform public.naxa_personal_attendance_end(sid); exception when others then denied:=true; end;
  if not denied then raise exception 'Duplicate close permitted'; end if;
  cases:=cases+1;
 end loop;
 if cases<3 then raise exception 'Insufficient professional fixtures'; end if;
 if has_function_privilege('anon','public.naxa_personal_attendance_start()','execute') then raise exception 'Anonymous grant'; end if;
 perform set_config('naxa.qa.attendance_cases',cases::text,true);
end $qa$;
select current_setting('naxa.qa.attendance_cases')::int as professional_cases,'PASS' as result;
rollback;