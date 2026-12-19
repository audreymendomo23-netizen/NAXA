do $$
declare c uuid:='aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'; d uuid:='bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'; r jsonb; token uuid; token2 uuid; n int;
begin
  if has_function_privilege('anon','public.exam_j1_reminders(uuid,text,uuid)','EXECUTE') then raise exception 'anon admission'; end if;
  set local role authenticated;
  perform set_config('request.jwt.claim.sub','33333333-3333-4333-8333-333333333333',true);
  begin perform exam_j1_reminders(c,'prepare'); raise exception 'capacité communication manquante contournée'; exception when insufficient_privilege then null; end;
  perform set_config('request.jwt.claim.sub','11111111-1111-4111-8111-111111111111',true);
  begin perform exam_j1_reminders(d,'prepare'); raise exception 'centre étranger admis'; exception when insufficient_privilege then null; end;
  r:=exam_j1_reminders(c,'prepare');
  token:=(r->>'audit_id')::uuid;
  if (r->>'eligible')::int<>2 or (select count(*) from exam_notifications)<>0 then raise exception 'préparation non pure ou mauvais périmètre'; end if;
  perform set_config('request.jwt.claim.sub','22222222-2222-4222-8222-222222222222',true);
  begin perform exam_j1_reminders(c,'confirm',token); raise exception 'auteur étranger admis'; exception when insufficient_privilege then null; end;
  reset role;
  update exam_appointments set status='cancelled' where item_name='Fixture annulation tardive';
  set local role authenticated;
  perform set_config('request.jwt.claim.sub','11111111-1111-4111-8111-111111111111',true);
  if (exam_j1_reminders(c,'confirm',token)->>'created')::int<>1 then raise exception 'confirmation incorrecte'; end if;
  begin perform exam_j1_reminders(c,'confirm',token); raise exception 'rejeu du jeton admis'; exception when insufficient_privilege then null; end;
  token2:=(exam_j1_reminders(c,'prepare')->>'audit_id')::uuid;
  if (exam_j1_reminders(c,'confirm',token2)->>'created')::int<>0 then raise exception 'doublon créé'; end if;
  select count(*) into n from exam_notifications;
  if n<>1 then raise exception 'périmètre de création incorrect'; end if;
  token2:=(exam_j1_reminders(c,'prepare')->>'audit_id')::uuid;
  reset role;
  update exam_staff_assignments set revoked_at=now() where user_id='11111111-1111-4111-8111-111111111111';
  set local role authenticated;
  begin perform exam_j1_reminders(c,'confirm',token2); raise exception 'droits révoqués admis'; exception when insufficient_privilege then null; end;
end
$$;
select 'PASS: pas de rappel avant accord, fenêtre J-1, annulation, isolation, révocation et déduplication';
