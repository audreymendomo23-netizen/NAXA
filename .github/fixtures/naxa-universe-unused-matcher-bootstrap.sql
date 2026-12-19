create schema if not exists private;
-- Stub for the unused Partenaire branch of the two canonical shared migration patches only.
-- The Delivery matcher is the actual function from the versioned migrations and is executed.
create function public.naxa_match_universe_payment_sms(uuid,text) returns jsonb language plpgsql as $$
declare v_ref text; v_intent_count integer; v_intent record; v_existing record;
begin
  select count(*) into v_intent_count
  from public.naxa_universe_payment_intents i
  where false;

  select * into v_intent from public.naxa_universe_payment_intents i
  for update;

  select * into v_existing from public.naxa_universe_payment_confirmations c
  where false;
  raise exception 'Stub hors périmètre';
end $$;
