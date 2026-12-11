-- Replay synthetic client only. Rollback all ticket/message rows; sequence values may advance.
begin;
create temp table closure_support_fixture on commit drop as select id from public.profiles where actif and role::text='client' limit 1;
grant select on closure_support_fixture to authenticated;
set local role authenticated;
do $test$ declare v_ticket uuid; v_ref text; v_client uuid:=(select id from closure_support_fixture); begin
 perform set_config('request.jwt.claim.sub',v_client::text,true); perform set_config('request.jwt.claim.role','authenticated',true);
 select ticket_id,reference_code into v_ticket,v_ref from public.open_naxa_support_ticket('technique','Recette clôture synthétique','Message de qualification annulé');
 if v_ticket is null or v_ref is null then raise exception 'No reference'; end if;
 if not exists(select 1 from public.tickets_support where id=v_ticket and auteur_profile_id=v_client and type='support_naxa') then raise exception 'Owner cannot see own ticket'; end if;
 if (select count(*) from public.messages_support where ticket_id=v_ticket and auteur_profile_id=v_client)<>1 then raise exception 'Missing first message'; end if;
 begin perform public.open_naxa_support_ticket('invalid','Recette clôture','Invalid category'); raise exception 'Invalid category accepted'; exception when sqlstate '22023' then null; end;
 begin perform public.open_naxa_support_ticket(null,'Recette clôture','Null category'); raise exception 'Null category accepted'; exception when sqlstate '22023' then null; end;
 perform set_config('request.jwt.claim.sub','eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee',true);
 if exists(select 1 from public.tickets_support where id=v_ticket) or exists(select 1 from public.messages_support where ticket_id=v_ticket) then raise exception 'Foreign read accepted'; end if;
 begin perform public.open_naxa_support_ticket('technique','Recette clôture','Invalid user'); raise exception 'Invalid user accepted'; exception when insufficient_privilege then null; end;
end $test$;
reset role;
select true ticket_created,true reference_created,true owner_read,true initial_message,true invalid_category_denied,true null_category_denied,true foreign_read_denied,true unknown_profile_denied;
rollback;
