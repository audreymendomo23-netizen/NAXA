-- A Promoteur payment is not a conversation; keep the receipt in the notification body.
-- Update only the two verified tokens in the installed function; preserve all other behavior and privileges.
do $naxa_fix$
declare
 target regprocedure := 'public.admin_confirmer_reglement_promoteur(uuid,uuid)'::regprocedure;
 before_def text := pg_get_functiondef(target);
 after_def text;
 col_before constant text := $p$insert into public.notifications(user_id,type,titre,corps,fil_id)$p$;
 col_after  constant text := $p$insert into public.notifications(user_id,type,titre,corps)$p$;
 arg_before constant text := $p$'. Reçu : '||v_recu||'.',r.id$p$;
 arg_after  constant text := $p$'. Reçu : '||v_recu||'.'$p$;
begin
 if strpos(before_def,col_before)=0 and strpos(before_def,arg_before)=0 and strpos(before_def,col_after)>0 and strpos(before_def,arg_after)>0 then
  return;
 end if;
 if cardinality(string_to_array(before_def,col_before))<>2 or cardinality(string_to_array(before_def,arg_before))<>2 then
  raise exception 'Unexpected Promoteur confirmation definition; review before patching';
 end if;
 after_def:=replace(replace(before_def,col_before,col_after),arg_before,arg_after);
 execute after_def;
end
$naxa_fix$;
