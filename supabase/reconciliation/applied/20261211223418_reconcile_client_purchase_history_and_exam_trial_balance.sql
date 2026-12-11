set local lock_timeout='5s';
set local statement_timeout='30s';
set local search_path=public,pg_catalog;
do $guard$ begin
 if to_regclass('public.client_achats') is not null or to_regclass('public.exam_accounting_trial_balance') is not null then raise exception 'View exists: re-audit'; end if;
 if (select count(*) from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname in ('reservations','reservation_items','produits','pharmacies','reservation_events','exam_chart_accounts','exam_journal_lines') and c.relrowsecurity)<>7 then raise exception 'Source RLS missing'; end if;
end $guard$;
create view public.client_achats with (security_invoker=true) as
SELECT r.id AS reservation_id,
    ri.produit_id,
    p.nom AS medicament,
    p.dci,
    p.dosage,
    p.forme,
    p.photo_url,
    ri.quantite,
    ri.prix_unitaire,
    ri.quantite * ri.prix_unitaire AS total_ligne,
    r.total AS total_transaction,
    r.paiement_ref AS reference_paiement,
    r.created_at AS reservation_creee_le,
    ph.id AS pharmacie_id,
    ph.nom AS pharmacie,
    ph.ville,
    ph.quartier,
    ph.adresse,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'status_changed'::text AND e.to_statut = 'confirmee'::resa_statut) AS confirmee_le,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'payment_declared'::text) AS paiement_declare_le,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'status_changed'::text AND e.to_statut = 'payee'::resa_statut) AS payee_le,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'status_changed'::text AND e.to_statut = 'retiree'::resa_statut) AS retiree_le,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'status_changed'::text AND e.to_statut = 'annulee'::resa_statut) AS annulee_le,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'status_changed'::text AND e.to_statut = 'expiree'::resa_statut) AS expiree_le,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'status_changed'::text AND (e.to_statut = ANY (ARRAY['payee'::resa_statut, 'retiree'::resa_statut]))) AS achat_le,
    min(e.occurred_at) FILTER (WHERE e.event_type = 'status_changed'::text AND (e.to_statut = ANY (ARRAY['payee'::resa_statut, 'retiree'::resa_statut]))) IS NOT NULL AS horodatage_achat_exact,
    r.statut
   FROM reservations r
     JOIN reservation_items ri ON ri.reservation_id = r.id
     JOIN produits p ON p.id = ri.produit_id
     JOIN pharmacies ph ON ph.id = r.pharmacie_id
     LEFT JOIN reservation_events e ON e.reservation_id = r.id
  WHERE r.client_id = auth.uid() AND (r.statut = ANY (ARRAY['payee'::resa_statut, 'retiree'::resa_statut]))
  GROUP BY r.id, ri.produit_id, p.nom, p.dci, p.dosage, p.forme, p.photo_url, ri.quantite, ri.prix_unitaire, r.total, r.paiement_ref, r.created_at, ph.id, ph.nom, ph.ville, ph.quartier, ph.adresse, r.statut;
revoke all on public.client_achats from public,anon,authenticated,service_role;
grant select on public.client_achats to authenticated,service_role;

create view public.exam_accounting_trial_balance with (security_invoker=true) as
SELECT a.center_id,
    a.id AS account_id,
    a.code,
    a.label,
    a.account_type,
    a.normal_side,
    COALESCE(sum(l.debit_fcfa), 0::numeric)::bigint AS total_debit_fcfa,
    COALESCE(sum(l.credit_fcfa), 0::numeric)::bigint AS total_credit_fcfa,
        CASE
            WHEN a.normal_side = 'debit'::text THEN (COALESCE(sum(l.debit_fcfa), 0::numeric) - COALESCE(sum(l.credit_fcfa), 0::numeric))::bigint
            ELSE (COALESCE(sum(l.credit_fcfa), 0::numeric) - COALESCE(sum(l.debit_fcfa), 0::numeric))::bigint
        END AS balance_fcfa
   FROM exam_chart_accounts a
     LEFT JOIN exam_journal_lines l ON l.account_id = a.id AND l.center_id = a.center_id
  WHERE a.is_active
  GROUP BY a.center_id, a.id, a.code, a.label, a.account_type, a.normal_side;
revoke all on public.exam_accounting_trial_balance from public,anon,authenticated,service_role;
grant select on public.exam_accounting_trial_balance to authenticated,service_role;

do $verify$ begin
 if (select count(*) from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname in ('client_achats','exam_accounting_trial_balance') and 'security_invoker=true'=any(c.reloptions) and has_table_privilege('authenticated',c.oid,'SELECT') and not has_table_privilege('anon',c.oid,'SELECT') and not has_table_privilege('authenticated',c.oid,'INSERT,UPDATE,DELETE'))<>2 then raise exception 'View access mismatch'; end if;
end $verify$;
