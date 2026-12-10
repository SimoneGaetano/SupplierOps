-- V6 — ordini d'acquisto: ordine derivato dall'offerta selezionata, righe con snapshot, approvazione.
--
-- Due tabelle nuove:
--   * purchase_order      : ordine con numero leggibile, due stati indipendenti e totali memorizzati;
--   * purchase_order_line : snapshot dei valori commerciali dell'offerta al momento della creazione.
--
-- Regole comuni:
--   * chiavi primarie UUID generate dall'applicazione;
--   * tutte le foreign key sono ON DELETE RESTRICT: un ordine entra nello storico e non si cancella
--     (si annulla con lo stato);
--   * colonne di audit valorizzate dall'applicazione con l'utente autenticato;
--   * il numero leggibile arriva da una sequence: il valore consumato da un rollback non viene
--     riutilizzato, quindi la sequenza può presentare buchi (accettato e documentato).

create sequence purchase_order_number_sequence start with 1 increment by 1;

comment on sequence purchase_order_number_sequence is
    'Progressivo del numero leggibile degli ordini d''acquisto; i valori consumati non sono riutilizzati';

create table purchase_order (
    id                 uuid                     not null,
    number             varchar(24)              not null,
    offer_id           uuid                     not null,
    rfq_id             uuid                     not null,
    supplier_id        uuid                     not null,
    status             varchar(20)              not null,
    fulfillment_status varchar(24)              not null,
    currency           varchar(3)               not null,
    subtotal           numeric(19,2)            not null,
    total_amount       numeric(19,2)            not null,
    approved_by        uuid,
    approved_at        timestamp with time zone,
    rejection_reason   varchar(500),
    version            bigint                   not null default 0,
    created_at         timestamp with time zone not null,
    updated_at         timestamp with time zone not null,
    created_by         uuid,
    updated_by         uuid,
    constraint pk_purchase_order primary key (id),
    constraint uq_purchase_order_number unique (number),
    -- Un solo ordine per offerta: è la difesa contro il doppio ordine, insieme al controllo del
    -- service. Un ordine nasce esclusivamente da un'offerta selezionata.
    constraint uq_purchase_order_offer unique (offer_id),
    -- Il formato del numero è prodotto dal server: il vincolo lo impone anche a chi scrive senza
    -- passare dall'applicazione.
    constraint ck_purchase_order_number check (number ~ '^PO-[0-9]{4}-[0-9]{6}$'),
    constraint ck_purchase_order_status
        check (status in ('DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'CANCELLED')),
    constraint ck_purchase_order_fulfillment_status
        check (fulfillment_status in ('NOT_STARTED', 'PARTIALLY_RECEIVED', 'RECEIVED')),
    -- La valuta è un codice ISO 4217 in maiuscolo, copiata dall'offerta: nessuna conversione.
    constraint ck_purchase_order_currency check (currency ~ '^[A-Z]{3}$'),
    constraint ck_purchase_order_amounts check (subtotal >= 0 and total_amount >= 0),
    -- In v1 non ci sono imposte né spese accessorie: il totale coincide con il subtotale.
    constraint ck_purchase_order_totals check (total_amount = subtotal),
    -- Approvato significa che esistono sia l'approvatore sia il momento dell'approvazione.
    constraint ck_purchase_order_approved
        check (status <> 'APPROVED' or (approved_by is not null and approved_at is not null)),
    -- Un rifiuto porta sempre con sé la motivazione.
    constraint ck_purchase_order_rejected
        check (status <> 'REJECTED' or rejection_reason is not null),
    constraint fk_purchase_order_offer foreign key (offer_id) references offer (id) on delete restrict,
    constraint fk_purchase_order_rfq foreign key (rfq_id) references rfq (id) on delete restrict,
    constraint fk_purchase_order_supplier foreign key (supplier_id) references supplier (id) on delete restrict,
    constraint fk_purchase_order_approved_by foreign key (approved_by) references app_user (id) on delete restrict,
    constraint fk_purchase_order_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_purchase_order_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table purchase_order is
    'Ordini d''acquisto derivati da un''offerta selezionata, con approvazione a un solo livello';
comment on column purchase_order.number is
    'Numero leggibile PO-<anno>-<6 cifre> generato dal server, unico e ricercabile';
comment on column purchase_order.offer_id is
    'Offerta selezionata da cui nasce l''ordine: il vincolo unico impedisce il doppio ordine';
comment on column purchase_order.fulfillment_status is
    'Adempimento dell''ordine, indipendente dallo stato di approvazione';
comment on column purchase_order.version is
    'Versione per il locking ottimistico: due approvazioni simultanee ne fanno riuscire una sola';

create index idx_purchase_order_supplier_id on purchase_order (supplier_id);
create index idx_purchase_order_status on purchase_order (status);
create index idx_purchase_order_created_by on purchase_order (created_by);
create index idx_purchase_order_created_at on purchase_order (created_at);

create table purchase_order_line (
    id                       uuid                     not null,
    purchase_order_id        uuid                     not null,
    offer_line_id            uuid                     not null,
    product_id               uuid                     not null,
    description_snapshot     varchar(300)             not null,
    unit_of_measure_snapshot varchar(20)              not null,
    unit_price_snapshot      numeric(19,4)            not null,
    quantity_ordered         numeric(18,4)            not null,
    line_total               numeric(19,2)            not null,
    quantity_received        numeric(18,4)            not null default 0,
    created_at               timestamp with time zone not null,
    updated_at               timestamp with time zone not null,
    created_by               uuid,
    updated_by               uuid,
    constraint pk_purchase_order_line primary key (id),
    -- Una riga dell'offerta diventa una sola riga d'ordine.
    constraint uq_purchase_order_line_offer_line unique (purchase_order_id, offer_line_id),
    constraint ck_purchase_order_line_unit_of_measure
        check (unit_of_measure_snapshot in ('PIECE', 'KG', 'LITRE', 'METRE', 'BOX', 'PACK')),
    constraint ck_purchase_order_line_unit_price check (unit_price_snapshot > 0),
    constraint ck_purchase_order_line_quantity check (quantity_ordered > 0),
    constraint ck_purchase_order_line_total check (line_total >= 0),
    -- La quantità ricevuta è cumulativa e non può superare quella ordinata; nasce a zero e la
    -- aggiorna la registrazione delle consegne.
    constraint ck_purchase_order_line_received
        check (quantity_received >= 0 and quantity_received <= quantity_ordered),
    constraint fk_purchase_order_line_order
        foreign key (purchase_order_id) references purchase_order (id) on delete restrict,
    constraint fk_purchase_order_line_offer_line
        foreign key (offer_line_id) references offer_line (id) on delete restrict,
    constraint fk_purchase_order_line_product
        foreign key (product_id) references product (id) on delete restrict,
    constraint fk_purchase_order_line_created_by
        foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_purchase_order_line_updated_by
        foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table purchase_order_line is
    'Righe d''ordine: snapshot di descrizione, unità e prezzo dell''offerta, con quantità ordinata';
comment on column purchase_order_line.description_snapshot is
    'Descrizione del prodotto copiata alla creazione: modifiche successive al catalogo non la toccano';
comment on column purchase_order_line.quantity_received is
    'Quantità cumulativa ricevuta: nasce a zero e non supera la quantità ordinata';

create index idx_purchase_order_line_order_id on purchase_order_line (purchase_order_id);
create index idx_purchase_order_line_offer_line_id on purchase_order_line (offer_line_id);
create index idx_purchase_order_line_product_id on purchase_order_line (product_id);
