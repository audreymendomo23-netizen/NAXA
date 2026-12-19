begin;

-- Physical handover is a separate operation. Monetary and stock rows remain untouched.
create table if not exists private.naxa_cashier_physical_handover (
  reservation_id uuid primary key references public.reservations(id),
  session_id uuid not null references public.caisses_sessions(id),
  cashier_id uuid not null references public.profiles(id),
  pharmacy_id uuid not null references public.pharmacies(id),
  handed_at timestamptz not null default clock_timestamp()
);
alter table private.naxa_cashier_physical_handover enable row level security;
revoke all on table private.naxa_cashier_physical_handover from public, anon, authenticated;

create or replace function public.caisse_confirmer_remise_reservation(
  p_reservation uuid, p_session uuid, p_code_retrait text
) returns jsonb
language plpgsql security definer set search_path=''
as $$
declare
  actor uuid := auth.uid();
  r public.reservations%rowtype;
  cs public.caisses_sessions%rowtype;
  v public.ventes%rowtype;
  h private.naxa_cashier_physical_handover%rowtype;
begin
  if actor is null or p_reservation is null or p_session is null
    or nullif(btrim(p_code_retrait),'') is null or length(p_code_retrait)>40 then
    raise exception 'Réservation, session et code requis';
  end if;
  -- Same reservation -> session order as reservation POS; close takes the same session lock.
  select * into r from public.reservations where id=p_reservation for update;
  if not found or r.mode is distinct from 'reservation' or
       r.code_paiement is null or upper(btrim(p_code_retrait)) is distinct from upper(r.code_paiement) or
       public.naxa_business_function()::text is distinct from 'caisse' or
       public.naxa_active_role_pharmacy() is distinct from r.pharmacie_id or
       public.naxa_caisse_actor_for_pharmacy(r.pharmacie_id) is distinct from true or
       private.naxa_scope_allows(actor,r.pharmacie_id,'PHARMACIE') is distinct from true then
    raise exception 'Remise non autorisée';
  end if;
  if r.statut='retiree' then
    select * into h from private.naxa_cashier_physical_handover where reservation_id=r.id;
    if found and h.session_id=p_session and h.cashier_id=actor and h.pharmacy_id=r.pharmacie_id then
      return jsonb_build_object('reservation_id',r.id,'session_id',p_session,'statut','retiree','repetition',true);
    end if;
    raise exception 'Remise déjà traitée dans un autre contexte';
  end if;
  if r.statut is distinct from 'payee' or r.preparation_statut is distinct from 'prete_au_retrait'
    or (r.expires_at is not null and r.expires_at<=clock_timestamp()) then
    raise exception 'Réservation non prête, non réglée ou expirée';
  end if;
  select s.* into cs from public.caisses_sessions s where s.id=p_session for update;
  if not found or cs.statut is distinct from 'ouverte' or cs.cloture_at is not null or cs.ouvert_par is distinct from actor then
    raise exception 'Session de caisse fermée ou hors périmètre';
  end if;
  perform 1 from public.caisses c where c.id=cs.caisse_id and c.pharmacie_id=r.pharmacie_id and c.actif for share nowait;
  if not found then raise exception 'Caisse inactive ou hors pharmacie'; end if;
  -- Do not wait on a sale lock potentially held by an operation that may itself need the session.
  select * into v from public.ventes where id=r.consumed_by_vente_id and reservation_id=r.id for update nowait;
  -- The settlement belongs to its historical session, which is allowed to be closed.
  -- Only the session physically handing over the items must belong to the current cashier and remain open.
  if not found or v.pharmacie_id is distinct from r.pharmacie_id or
     not exists(select 1 from public.caisses_sessions sale_session
       join public.caisses sale_till on sale_till.id=sale_session.caisse_id
       where sale_session.id=v.caisse_session_id and sale_till.pharmacie_id=r.pharmacie_id) or
     v.statut is distinct from 'payee' or v.total_net is distinct from r.total or
     not exists(select 1 from public.vente_paiements vp where vp.vente_id=v.id) or
     (select coalesce(sum(vp.montant),0) from public.vente_paiements vp where vp.vente_id=v.id) is distinct from v.total_net::bigint then
    raise exception 'Règlement POS non confirmé pour cette pharmacie';
  end if;
  if r.credit_request_id is null then
    if r.paiement_statut is distinct from 'effectue' then raise exception 'Règlement non confirmé'; end if;
  else
    perform 1 from public.client_credit_requests q where q.id=r.credit_request_id and q.reservation_id=r.id
      and q.pharmacie_id=r.pharmacie_id and q.client_id=r.client_id and q.origine='marketplace'
      and q.statut='approuvee' and q.vente_id=v.id and q.consumed_at is not null for share nowait;
    if not found then raise exception 'Crédit non finalisé sur cette réservation'; end if;
  end if;
  -- Revalidate elapsed-time after lock waits; never charge or update inventory here.
  if r.expires_at is not null and r.expires_at<=clock_timestamp() then raise exception 'Réservation expirée'; end if;
  perform private.set_reservation_status(r.id,'retiree'::public.resa_statut);
  insert into private.naxa_cashier_physical_handover(reservation_id,session_id,cashier_id,pharmacy_id)
  values (r.id,p_session,actor,r.pharmacie_id);
  return jsonb_build_object('reservation_id',r.id,'session_id',p_session,'statut','retiree','repetition',false);
end;
$$;
revoke all on function public.caisse_confirmer_remise_reservation(uuid,uuid,text) from public, anon, authenticated;
grant execute on function public.caisse_confirmer_remise_reservation(uuid,uuid,text) to authenticated;
commit;
