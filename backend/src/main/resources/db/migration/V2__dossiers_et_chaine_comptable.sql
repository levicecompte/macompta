-- MaCompta V2 : dossiers société, exercices, journaux paramétrables, statuts d'écriture,
-- lettrage, pointage, analytique, trésorerie prévisionnelle, déclarations de TVA, archives légales.
-- Les données de la V1 sont reprises dans un dossier « Mon entreprise ».

create table dossier (
    id                      uuid          primary key,
    raison_sociale          varchar(120)  not null,
    forme_juridique         varchar(60),
    capital                 numeric(15,2),
    rcs                     varchar(60),
    siret                   varchar(14),
    code_ape                varchar(6),
    adresse                 varchar(255),
    code_postal             varchar(10),
    ville                   varchar(80),
    telephone               varchar(30),
    email                   varchar(120),
    expert_nom              varchar(120),
    expert_email            varchar(120),
    expert_telephone        varchar(30),
    monnaie                 varchar(3)    not null default 'EUR',
    decimales               smallint      not null default 2,
    compte_attente          varchar(11)   not null default '471000',
    analytique_obligatoire  boolean       not null default false,
    taux_penalites          numeric(7,4)  not null default 10,
    indemnite_recouvrement  numeric(15,2) not null default 40,
    tva_assujetti           boolean       not null default true,
    tva_regime              varchar(10)   not null default 'REEL',
    tva_exigibilite         varchar(14)   not null default 'DEBITS',
    mot_de_passe            varchar(255),
    demonstration           boolean       not null default false,
    dernier_mouvement       bigint        not null default 0,
    cree_le                 timestamptz   not null default now(),
    constraint ck_dossier_decimales check (decimales between 0 and 3),
    constraint ck_dossier_regime check (tva_regime in ('REEL', 'SIMPLIFIE')),
    constraint ck_dossier_exigibilite check (tva_exigibilite in ('DEBITS', 'ENCAISSEMENTS'))
);

create table exercice (
    id          uuid        primary key,
    dossier_id  uuid        not null references dossier (id) on delete cascade,
    debut       date        not null,
    fin         date        not null,
    cloture     boolean     not null default false,
    cloture_le  timestamptz,
    constraint ck_exercice_dates check (fin > debut),
    constraint uk_exercice_debut unique (dossier_id, debut)
);

create table journal (
    dossier_id         uuid        not null references dossier (id) on delete cascade,
    code               varchar(2)  not null,
    libelle            varchar(60) not null,
    type               varchar(20) not null,
    contrepartie       varchar(11),
    numerotation_auto  boolean     not null default false,
    prochaine_piece    bigint      not null default 1,
    controle_doublons  boolean     not null default true,
    primary key (dossier_id, code),
    constraint ck_journal_code check (code ~ '^[A-Z0-9]{1,2}$'),
    constraint ck_journal_type check (type in
        ('ACHATS', 'VENTES', 'BANQUE', 'CAISSE', 'OPERATIONS_DIVERSES', 'A_NOUVEAUX'))
);

create table mode_paiement (
    dossier_id  uuid        not null references dossier (id) on delete cascade,
    code        varchar(6)  not null,
    libelle     varchar(60) not null,
    primary key (dossier_id, code)
);

create table code_analytique (
    dossier_id  uuid         not null references dossier (id) on delete cascade,
    code        varchar(13)  not null,
    libelle     varchar(120) not null,
    budgetaire  boolean      not null default true,
    primary key (dossier_id, code)
);

create table budget_analytique (
    dossier_id   uuid          not null,
    code         varchar(13)   not null,
    exercice_id  uuid          not null references exercice (id) on delete cascade,
    montant      numeric(15,2) not null,
    primary key (dossier_id, code, exercice_id),
    foreign key (dossier_id, code) references code_analytique (dossier_id, code) on delete cascade
);

create table prevision_tresorerie (
    id          uuid          primary key,
    dossier_id  uuid          not null references dossier (id) on delete cascade,
    mois        date          not null,
    libelle     varchar(120)  not null,
    montant     numeric(15,2) not null,
    constraint ck_prevision_mois check (extract(day from mois) = 1)
);

create table declaration_tva (
    id                  uuid          primary key,
    dossier_id          uuid          not null references dossier (id) on delete cascade,
    type                varchar(10)   not null,
    debut               date          not null,
    fin                 date          not null,
    tva_collectee       numeric(15,2) not null,
    tva_deductible      numeric(15,2) not null,
    credit_anterieur    numeric(15,2) not null,
    tva_due             numeric(15,2) not null,
    credit_a_reporter   numeric(15,2) not null,
    detail              text          not null,
    ecriture_id         uuid,
    cree_le             timestamptz   not null default now(),
    constraint ck_declaration_type check (type in ('CA3', 'CA12', 'ACOMPTE'))
);

create table archive (
    id           uuid         primary key,
    dossier_id   uuid         not null references dossier (id) on delete cascade,
    exercice_id  uuid         not null references exercice (id) on delete cascade,
    nom          varchar(120) not null,
    empreinte    varchar(64)  not null,
    contenu      bytea        not null,
    cree_le      timestamptz  not null default now()
);

-- Reprise de la V1 : un dossier par défaut s'il existe déjà des comptes ou des écritures.
insert into dossier (id, raison_sociale)
select '00000000-0000-0000-0000-000000000001', 'Mon entreprise'
where exists (select 1 from compte) or exists (select 1 from ecriture);

-- Un exercice civil par année portant des écritures, jusqu'à l'année en cours.
insert into exercice (id, dossier_id, debut, fin)
select gen_random_uuid(), d.id, make_date(annee, 1, 1), make_date(annee, 12, 31)
from dossier d,
     generate_series(
         (select coalesce(extract(year from min(date_ecriture))::int, extract(year from current_date)::int) from ecriture),
         greatest((select coalesce(extract(year from max(date_ecriture))::int, 0) from ecriture),
                  extract(year from current_date)::int)) as annee;

insert into journal (dossier_id, code, libelle, type)
select d.id, j.code, j.libelle, j.type
from dossier d,
     (values ('AC', 'Achats', 'ACHATS'), ('VE', 'Ventes', 'VENTES'), ('BQ', 'Banque', 'BANQUE'),
             ('OD', 'Opérations diverses', 'OPERATIONS_DIVERSES'), ('AN', 'À-nouveaux', 'A_NOUVEAUX'))
         as j (code, libelle, type);

insert into mode_paiement (dossier_id, code, libelle)
select d.id, m.code, m.libelle
from dossier d,
     (values ('CHQ', 'Chèque'), ('VIR', 'Virement'), ('CB', 'Carte bancaire'), ('ESP', 'Espèces'),
             ('PRLV', 'Prélèvement'), ('LCR', 'Effet de commerce')) as m (code, libelle);

-- Compte : rattaché à un dossier, numéro alphanumérique pour les comptes de tiers (411DUPONT),
-- options de saisie, fiches tiers / banque / TVA.
alter table ligne_ecriture drop constraint ligne_ecriture_compte_numero_fkey;
alter table compte drop constraint uk_compte_numero;
alter table compte drop constraint ck_compte_numero;
alter table compte add column dossier_id uuid references dossier (id) on delete cascade;
update compte set dossier_id = '00000000-0000-0000-0000-000000000001';
alter table compte alter column dossier_id set not null;
alter table compte alter column numero type varchar(11);
alter table compte add constraint uk_compte_numero unique (dossier_id, numero);
alter table compte add constraint ck_compte_numero check (numero ~ '^[1-8][0-9]{2}[0-9A-Z]{0,8}$');
alter table compte
    add column saisie_autorisee      boolean       not null default true,
    add column lettrable             boolean       not null default false,
    add column pointable             boolean       not null default false,
    add column echeance              boolean       not null default false,
    add column quantite              boolean       not null default false,
    add column exonere_tva           boolean       not null default false,
    add column analytique_defaut     varchar(13),
    add column compte_tva_defaut     varchar(11),
    add column contrepartie_defaut   varchar(11),
    add column compteur_lettrage     integer       not null default 0,
    add column tiers_siret           varchar(14),
    add column tiers_adresse         varchar(255),
    add column tiers_code_postal     varchar(10),
    add column tiers_ville           varchar(80),
    add column tiers_telephone       varchar(30),
    add column tiers_email           varchar(120),
    add column tiers_mode_paiement   varchar(6),
    add column tiers_delai_jours     integer,
    add column tiers_fin_de_mois     boolean,
    add column tiers_encours         numeric(15,2),
    add column tiers_tva_debits      boolean,
    add column tiers_relance         boolean,
    add column banque_iban           varchar(34),
    add column banque_bic            varchar(11),
    add column banque_domiciliation  varchar(120),
    add column banque_titulaire      varchar(120),
    add column banque_decouvert      numeric(15,2),
    add column banque_import         text,
    add column tva_type              varchar(30),
    add column tva_taux              numeric(5,2);
update compte set lettrable = true, echeance = true where numero like '40%' or numero like '41%';
update compte set pointable = true where numero like '51%' or numero like '53%';

-- Écriture : dossier, statut, numéro de mouvement attribué à la validation, n° de pièce.
alter table ecriture drop constraint ck_ecriture_journal;
alter table ecriture add column dossier_id uuid references dossier (id) on delete cascade;
update ecriture set dossier_id = '00000000-0000-0000-0000-000000000001';
alter table ecriture alter column dossier_id set not null;
alter table ecriture
    add column numero_mouvement bigint,
    add column piece            varchar(15),
    add column statut           varchar(10) not null default 'BROUILLARD',
    add column origine_id       uuid,
    add column valide_le        timestamptz;
alter table ecriture add constraint ck_ecriture_statut check (statut in ('BROUILLARD', 'SIMULATION', 'VALIDEE'));
alter table ecriture add constraint ck_ecriture_mouvement check ((statut = 'VALIDEE') = (numero_mouvement is not null));
alter table ecriture add constraint uk_ecriture_mouvement unique (dossier_id, numero_mouvement);
alter table ecriture add constraint fk_ecriture_journal foreign key (dossier_id, journal) references journal (dossier_id, code);
drop index ix_ecriture_date;
create index ix_ecriture_dossier_date on ecriture (dossier_id, date_ecriture desc, cree_le desc);

-- Ligne : identifiant UUID (cible du lettrage et du pointage), zones de saisie détaillées.
alter table ligne_ecriture add column uid uuid not null default gen_random_uuid();
alter table ligne_ecriture drop constraint ligne_ecriture_pkey;
alter table ligne_ecriture drop column id;
alter table ligne_ecriture rename column uid to id;
alter table ligne_ecriture alter column id drop default;
alter table ligne_ecriture add primary key (id);
alter table ligne_ecriture add column dossier_id uuid;
update ligne_ecriture l set dossier_id = e.dossier_id from ecriture e where e.id = l.ecriture_id;
alter table ligne_ecriture alter column dossier_id set not null;
alter table ligne_ecriture alter column compte_numero type varchar(11);
alter table ligne_ecriture
    add column libelle        varchar(255),
    add column echeance       date,
    add column mode_paiement  varchar(6),
    add column reference      varchar(15),
    add column analytique     varchar(13),
    add column quantite       numeric(15,3),
    add column lettrage       varchar(4),
    add column pointage       date;
alter table ligne_ecriture add constraint fk_ligne_compte
    foreign key (dossier_id, compte_numero) references compte (dossier_id, numero);
drop index ix_ligne_compte;
create index ix_ligne_dossier_compte on ligne_ecriture (dossier_id, compte_numero);

alter table dossier              enable row level security;
alter table exercice             enable row level security;
alter table journal              enable row level security;
alter table mode_paiement        enable row level security;
alter table code_analytique      enable row level security;
alter table budget_analytique    enable row level security;
alter table prevision_tresorerie enable row level security;
alter table declaration_tva      enable row level security;
alter table archive              enable row level security;
