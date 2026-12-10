-- MaCompta : plan comptable et écritures en partie double.

create table compte (
    id      uuid         primary key,
    numero  varchar(8)   not null,
    libelle varchar(255) not null,
    cree_le timestamptz  not null default now(),
    constraint uk_compte_numero unique (numero),
    constraint ck_compte_numero check (numero ~ '^[1-8][0-9]{2,7}$')
);

create table ecriture (
    id            uuid         primary key,
    date_ecriture date         not null,
    journal       varchar(2)   not null,
    libelle       varchar(255) not null,
    cree_le       timestamptz  not null default now(),
    constraint ck_ecriture_journal check (journal in ('AC', 'VE', 'BQ', 'OD'))
);

create index ix_ecriture_date on ecriture (date_ecriture desc, cree_le desc);

create table ligne_ecriture (
    id            bigint        generated always as identity primary key,
    ecriture_id   uuid          not null references ecriture (id) on delete cascade,
    rang          integer       not null,
    compte_numero varchar(8)    not null references compte (numero),
    debit         numeric(15,2) not null default 0,
    credit        numeric(15,2) not null default 0,
    constraint uk_ligne_rang unique (ecriture_id, rang),
    constraint ck_ligne_un_seul_sens check (
        (debit > 0 and credit = 0) or (credit > 0 and debit = 0)
    )
);

create index ix_ligne_compte on ligne_ecriture (compte_numero);

-- Supabase expose le schéma public via son API REST (rôles anon / authenticated).
-- On active RLS sans aucune policy : seul le backend (rôle postgres, propriétaire
-- des tables) y accède. Ajouter des policies si l'API Supabase doit être utilisée.
alter table compte         enable row level security;
alter table ecriture       enable row level security;
alter table ligne_ecriture enable row level security;
