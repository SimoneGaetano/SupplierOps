-- V4 — richieste di offerta: RFQ, righe e fornitori invitati.
--
-- Tre tabelle:
--   * rfq                  : documento indirizzato a fornitori selezionati, con numero leggibile;
--   * rfq_line             : riga della RFQ, un prodotto e la quantità richiesta;
--   * rfq_invited_supplier : destinatari della RFQ, con data di invito.
--
-- Regole comuni:
--   * chiavi primarie UUID generate dall'applicazione;
--   * tutte le foreign key sono ON DELETE RESTRICT: una RFQ inviata resta nello storico e non
--     si cancella (le righe e gli inviti di una bozza vengono invece sostituiti dal service);
--   * colonne di audit valorizzate dall'applicazione con l'utente autenticato: la RFQ ha le
--     quattro colonne complete, l'elenco degli invitati registra la data in `invited_at` e chi
--     ha invitato in `created_by` (una riga di elenco non viene mai modificata);
--   * il numero leggibile arriva da una sequence: il valore consumato da un rollback non viene
--     riutilizzato, quindi la sequenza può presentare buchi (accettato e documentato).

create sequence rfq_number_sequence start with 1 increment by 1;

comment on sequence rfq_number_sequence is
    'Progressivo del numero leggibile delle RFQ; i valori consumati non vengono riutilizzati';

create table rfq (
    id           uuid                     not null,
    number       varchar(24)              not null,
    title        varchar(200)             not null,
    description  varchar(2000),
    status       varchar(20)              not null,
    due_date     date,
    sent_at      timestamp with time zone,
    closed_at    timestamp with time zone,
    cancelled_at timestamp with time zone,
    awarded_at   timestamp with time zone,
    created_at   timestamp with time zone not null,
    updated_at   timestamp with time zone not null,
    created_by   uuid,
    updated_by   uuid,
    constraint pk_rfq primary key (id),
    constraint uq_rfq_number unique (number),
    -- Il formato del numero è prodotto dal server: il vincolo impedisce valori fuori standard
    -- anche a una scrittura che non passi dall'applicazione.
    constraint ck_rfq_number check (number ~ '^RFQ-[0-9]{4}-[0-9]{6}$'),
    constraint ck_rfq_status check (status in ('DRAFT', 'SENT', 'CLOSED', 'CANCELLED', 'AWARDED')),
    -- Da SENT in poi sono avvenuti sia l'invio sia la definizione della scadenza. Una bozza non
    -- ha ancora scadenza; una bozza annullata può non averla mai avuta.
    constraint ck_rfq_sent_at check (status in ('DRAFT', 'CANCELLED') or sent_at is not null),
    constraint ck_rfq_due_date check (status in ('DRAFT', 'CANCELLED') or due_date is not null),
    -- Uno stato raggiunto lascia la sua data: chiusura, annullamento e aggiudicazione non
    -- possono risultare senza il momento in cui sono avvenuti.
    constraint ck_rfq_closed_at check (status <> 'CLOSED' or closed_at is not null),
    constraint ck_rfq_cancelled_at check (status <> 'CANCELLED' or cancelled_at is not null),
    constraint ck_rfq_awarded_at check (status <> 'AWARDED' or awarded_at is not null),
    constraint fk_rfq_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_rfq_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table rfq is
    'Richieste di offerta: indirizzate a fornitori selezionati, immutabili dopo l''invio';
comment on column rfq.number is
    'Numero leggibile RFQ-<anno>-<6 cifre> generato dal server, unico e ricercabile';
comment on column rfq.due_date is
    'Termine per le offerte (data di calendario): obbligatoria all''invio, nessuna chiusura automatica';

create index idx_rfq_status on rfq (status);
create index idx_rfq_created_by on rfq (created_by);
create index idx_rfq_due_date on rfq (due_date);

create table rfq_line (
    id                 uuid                     not null,
    rfq_id             uuid                     not null,
    product_id         uuid                     not null,
    quantity_requested numeric(18,4)            not null,
    note               varchar(500),
    created_at         timestamp with time zone not null,
    updated_at         timestamp with time zone not null,
    created_by         uuid,
    updated_by         uuid,
    constraint pk_rfq_line primary key (id),
    -- Un prodotto compare al più una volta nella stessa richiesta di offerta.
    constraint uq_rfq_line_product unique (rfq_id, product_id),
    constraint ck_rfq_line_quantity check (quantity_requested > 0),
    constraint fk_rfq_line_rfq foreign key (rfq_id) references rfq (id) on delete restrict,
    constraint fk_rfq_line_product foreign key (product_id) references product (id) on delete restrict,
    constraint fk_rfq_line_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_rfq_line_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table rfq_line is
    'Righe della richiesta di offerta: un prodotto per riga, quantità richiesta maggiore di zero';

create index idx_rfq_line_rfq_id on rfq_line (rfq_id);

create table rfq_invited_supplier (
    rfq_id      uuid                     not null,
    supplier_id uuid                     not null,
    invited_at  timestamp with time zone not null,
    created_by  uuid,
    constraint pk_rfq_invited_supplier primary key (rfq_id, supplier_id),
    constraint fk_rfq_invited_supplier_rfq foreign key (rfq_id) references rfq (id) on delete restrict,
    constraint fk_rfq_invited_supplier_supplier foreign key (supplier_id) references supplier (id) on delete restrict,
    constraint fk_rfq_invited_supplier_created_by foreign key (created_by) references app_user (id) on delete restrict
);

comment on table rfq_invited_supplier is
    'Fornitori destinatari della richiesta di offerta: chiave composta, con data dell''invito';

create index idx_rfq_invited_supplier_supplier_id on rfq_invited_supplier (supplier_id);
