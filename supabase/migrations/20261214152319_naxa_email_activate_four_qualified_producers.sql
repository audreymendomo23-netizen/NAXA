-- Production migration applied and verified 2026-12-14; no historical replay.
alter table public.exam_staff_invites enable trigger trg_naxa_exam_invite_email_events;
alter table public.naxa_livreur_invites enable trigger trg_naxa_livreur_invite_email_events;
alter table public.admin_partner_dossiers enable trigger trg_naxa_partner_dossier_email_events;
alter table public.partner_independent_agreements enable trigger trg_naxa_home_agreement_email_events;
