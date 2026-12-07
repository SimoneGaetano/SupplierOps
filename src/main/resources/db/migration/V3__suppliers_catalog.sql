-- V3 — anagrafiche di procurement: fornitori, contatti e prodotti.
--
-- Tre tabelle:
--   * supplier         : anagrafica del fornitore, identificata da nome e partita IVA;
--   * supplier_contact : contatti 0..N del fornitore, con al più uno primario;
--   * product          : articolo di catalogo, identificato dallo SKU.
--
-- Regole comuni:
--   * chiavi primarie UUID generate dall'applicazione;
--   * tutte le foreign key sono ON DELETE RESTRICT: fornitori e prodotti non si cancellano,
--     si disattivano tramite `active`; l'unica cancellazione fisica ammessa è quella dei
--     contatti, che non hanno storico e non sono referenziati da altri documenti;
--   * colonne di audit su tutte le tabelle, valorizzate dall'applicazione con l'utente
--     autenticato;
--   * la partita IVA è salvata normalizzata (spazi rimossi, maiuscolo) e il vincolo di
--     unicità opera sul valore pulito: due scritture dello stesso numero in forme diverse
--     restano un duplicato.

create table supplier (
    id           uuid                     not null,
    name         varchar(150)             not null,
    vat_number   varchar(32)              not null,
    email        varchar(320),
    phone        varchar(40),
    address_line varchar(200),
    city         varchar(100),
    postal_code  varchar(20),
    country_code varchar(2)               not null,
    active       boolean                  not null,
    created_at   timestamp with time zone not null,
    updated_at   timestamp with time zone not null,
    created_by   uuid,
    updated_by   uuid,
    constraint pk_supplier primary key (id),
    constraint uq_supplier_vat_number unique (vat_number),
    -- Il codice paese è ISO 3166-1 alpha-2 e viene salvato già in maiuscolo.
    constraint ck_supplier_country_code check (country_code ~ '^[A-Z]{2}$'),
    -- Il vincolo riflette la normalizzazione applicata prima del salvataggio: lettere e cifre.
    constraint ck_supplier_vat_number check (vat_number ~ '^[A-Z0-9]{4,32}$'),
    constraint fk_supplier_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_supplier_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table supplier is 'Anagrafica fornitori: identificata da nome e partita IVA normalizzata, si disattiva ma non si cancella';
comment on column supplier.vat_number is 'Partita IVA senza spazi e in maiuscolo; unicità sul valore normalizzato';

create table supplier_contact (
    id              uuid                     not null,
    supplier_id     uuid                     not null,
    full_name       varchar(150)             not null,
    email           varchar(320)             not null,
    phone           varchar(40),
    job_title       varchar(100),
    primary_contact boolean                  not null,
    created_at      timestamp with time zone not null,
    updated_at      timestamp with time zone not null,
    created_by      uuid,
    updated_by      uuid,
    constraint pk_supplier_contact primary key (id),
    constraint fk_supplier_contact_supplier foreign key (supplier_id) references supplier (id) on delete restrict,
    constraint fk_supplier_contact_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_supplier_contact_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table supplier_contact is 'Contatti del fornitore: dati di recapito, al più uno primario, gli unici cancellabili fisicamente';

-- Al più un contatto primario per fornitore. L'indice unico è parziale: riguarda solo le righe
-- con primary_contact = true, quindi gli altri contatti non sono limitati.
create unique index uq_supplier_contact_primary on supplier_contact (supplier_id) where primary_contact;

create index idx_supplier_contact_supplier_id on supplier_contact (supplier_id);

create table product (
    id              uuid                     not null,
    sku             varchar(64)              not null,
    name            varchar(150)             not null,
    description     varchar(1000),
    unit_of_measure varchar(20)              not null,
    active          boolean                  not null,
    created_at      timestamp with time zone not null,
    updated_at      timestamp with time zone not null,
    created_by      uuid,
    updated_by      uuid,
    constraint pk_product primary key (id),
    constraint uq_product_sku unique (sku),
    constraint ck_product_unit_of_measure check (unit_of_measure in
        ('PIECE', 'KG', 'LITRE', 'METRE', 'BOX', 'PACK')),
    constraint fk_product_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_product_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table product is 'Catalogo prodotti: SKU unico, unità di misura da un insieme chiuso, si disattiva ma non si cancella';
comment on column product.description is 'Descrizione libera facoltativa, fino a 1000 caratteri';
