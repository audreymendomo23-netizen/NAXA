-- Disposable production-shape rehearsal. No assignment, entitlement or suspension data seeded.
begin;
set local lock_timeout='1500ms';
set local search_path=pg_catalog,public;
insert into public.naxa_roles(code,libelle,description,categorie,portee,assignable,actif)
values ('prestations','Prestations à domicile','Accès à un espace professionnel SPD selon un membership actif.','PROFESSIONNEL','RESEAU',false,true);
create table public.naxa_partner_architectures(
 partner_id uuid not null, architecture_code text not null, assigned_by uuid, assigned_at timestamp with time zone not null default now(), active boolean not null default false, max_responsables integer not null default 0, max_caisses integer,
 CHECK ((architecture_code = ANY (ARRAY['ORPHELIN'::text, 'PARENTS_ENFANTS'::text, 'PARENTS_AINES_CADETS'::text, 'HYBRIDE'::text]))),
 CHECK (((max_caisses IS NULL) OR (max_caisses >= 0))),
 CHECK ((max_responsables >= 0)),
 PRIMARY KEY (partner_id),
 FOREIGN KEY (assigned_by) REFERENCES profiles(id) ON DELETE SET NULL,
 FOREIGN KEY (partner_id) REFERENCES partners(id) ON DELETE RESTRICT
);
alter table public.naxa_partner_architectures enable row level security;
revoke all on public.naxa_partner_architectures from public,anon,authenticated,service_role;
create table public.naxa_partner_professional_assignments(
 id uuid not null default gen_random_uuid(), profile_id uuid not null, partner_id uuid not null, fonction text not null, role_code text not null, statut text not null default 'active'::text, nature_affectation text not null default 'ordinaire'::text, motif text not null, commence_at timestamp with time zone not null, expire_at timestamp with time zone, accorde_par uuid not null, accorde_at timestamp with time zone not null default now(), revoque_par uuid, revoque_at timestamp with time zone, motif_revocation text, created_at timestamp with time zone not null default now(),
 CHECK ((((nature_affectation = 'ordinaire'::text) AND (expire_at IS NULL)) OR ((nature_affectation = 'urgence'::text) AND (expire_at IS NOT NULL) AND (expire_at > commence_at)))),
 CHECK ((((statut = 'active'::text) AND (revoque_par IS NULL) AND (revoque_at IS NULL)) OR ((statut = 'revoked'::text) AND (revoque_par IS NOT NULL) AND (revoque_at IS NOT NULL)))),
 CHECK ((fonction = role_code)),
 CHECK (((length(TRIM(BOTH FROM motif)) >= 5) AND (length(TRIM(BOTH FROM motif)) <= 500))),
 CHECK ((nature_affectation = ANY (ARRAY['ordinaire'::text, 'urgence'::text]))),
 PRIMARY KEY (id),
 CHECK ((statut = ANY (ARRAY['active'::text, 'revoked'::text]))),
 FOREIGN KEY (accorde_par) REFERENCES profiles(id) ON DELETE RESTRICT,
 FOREIGN KEY (partner_id) REFERENCES partners(id) ON DELETE RESTRICT,
 FOREIGN KEY (profile_id) REFERENCES profiles(id) ON DELETE RESTRICT,
 FOREIGN KEY (revoque_par) REFERENCES profiles(id) ON DELETE RESTRICT,
 FOREIGN KEY (role_code) REFERENCES naxa_roles(code) ON DELETE RESTRICT
);
alter table public.naxa_partner_professional_assignments enable row level security;
revoke all on public.naxa_partner_professional_assignments from public,anon,authenticated,service_role;
create table public.naxa_professional_account_domains(
 profile_id uuid not null, domain_code text not null, created_at timestamp with time zone not null default now(),
 CHECK ((domain_code = ANY (ARRAY['PHARMACIE'::text, 'PARAPHARMACIE'::text]))),
 PRIMARY KEY (profile_id),
 FOREIGN KEY (profile_id) REFERENCES profiles(id) ON DELETE RESTRICT
);
alter table public.naxa_professional_account_domains enable row level security;
revoke all on public.naxa_professional_account_domains from public,anon,authenticated,service_role;
alter table public.naxa_profile_active_roles add column partner_id uuid references public.partners(id) on delete restrict,
 drop constraint naxa_profile_active_roles_scope_ck,
 add constraint naxa_profile_active_roles_scope_ck CHECK ((((role_code = ANY (ARRAY['admin'::text, 'client'::text])) AND (pharmacie_id IS NULL) AND (partner_id IS NULL)) OR ((role_code = 'promoteur'::text) AND (pharmacie_id IS NULL)) OR ((role_code = ANY (ARRAY['pharmacie'::text, 'caisse'::text])) AND (pharmacie_id IS NOT NULL) AND (partner_id IS NULL)) OR ((role_code <> ALL (ARRAY['admin'::text, 'client'::text, 'promoteur'::text, 'pharmacie'::text, 'caisse'::text])) AND (((pharmacie_id IS NOT NULL) AND (partner_id IS NULL)) OR ((pharmacie_id IS NULL) AND (partner_id IS NOT NULL))))));
create index naxa_jia_partner_scope_read on public.naxa_partner_professional_assignments(profile_id,partner_id,role_code) where statut='active';
commit;
