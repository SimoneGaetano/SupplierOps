-- V5 — offerte dei fornitori: offerte, righe e protezione della selezione.
--
-- Due tabelle nuove e una modifica alla richiesta di offerta:
--   * offer      : offerta di un fornitore invitato, collegata a una RFQ e a un fornitore;
--   * offer_line : prezzo unitario e tempi per una riga della RFQ;
--   * rfq.version: locking ottimistico sulla richiesta di offerta.
--
-- Regole comuni:
--   * chiavi primarie UUID generate dall'applicazione;
--   * tutte le foreign key sono ON DELETE RESTRICT: offerte e righe restano nello storico;
--   * colonne di audit valorizzate dall'applicazione con l'utente autenticato;
--   * nessun totale memorizzato: prezzo unitario e quantità bastano, il totale si calcola in
--     lettura. Un totale salvato potrebbe invecchiare o contraddire le righe.

-- Il version serve alla selezione: due aggiudicazioni simultanee della stessa richiesta devono
-- fallire una, non produrre due vincitori. Il default permette gli inserimenti che non conoscono
-- ancora la colonna (dati di test e strumenti esterni).
alter table rfq add column version bigint not null default 0;

comment on column rfq.version is
    'Versione per il locking ottimistico: la selezione dell''offerta aggiorna la richiesta una volta sola';

create table offer (
    id           uuid                     not null,
    rfq_id       uuid                     not null,
    supplier_id  uuid                     not null,
    status       varchar(20)              not null,
    currency     varchar(3)               not null,
    valid_until  date,
    note         varchar(1000),
    submitted_at timestamp with time zone,
    withdrawn_at timestamp with time zone,
    selected_at  timestamp with time zone,
    rejected_at  timestamp with time zone,
    created_at   timestamp with time zone not null,
    updated_at   timestamp with time zone not null,
    created_by   uuid,
    updated_by   uuid,
    constraint pk_offer primary key (id),
    -- Un fornitore risponde una volta sola a una richiesta di offerta.
    constraint uq_offer_rfq_supplier unique (rfq_id, supplier_id),
    constraint ck_offer_status check (status in ('DRAFT', 'SUBMITTED', 'SELECTED', 'REJECTED', 'WITHDRAWN')),
    -- La valuta è un codice ISO 4217 in maiuscolo; in v1 ne è ammessa una sola, decisa dal server.
    constraint ck_offer_currency check (currency ~ '^[A-Z]{3}$'),
    -- Presentata, selezionata o rifiutata significa che l'offerta è arrivata al compratore.
    constraint ck_offer_submitted_at check (status in ('DRAFT', 'WITHDRAWN') or submitted_at is not null),
    -- La validità è obbligatoria per presentarsi, non per aprire una bozza.
    constraint ck_offer_valid_until check (status in ('DRAFT', 'WITHDRAWN') or valid_until is not null),
    -- Ogni esito lascia il momento in cui è avvenuto.
    constraint ck_offer_withdrawn_at check (status <> 'WITHDRAWN' or withdrawn_at is not null),
    constraint ck_offer_selected_at check (status <> 'SELECTED' or selected_at is not null),
    constraint ck_offer_rejected_at check (status <> 'REJECTED' or rejected_at is not null),
    constraint fk_offer_rfq foreign key (rfq_id) references rfq (id) on delete restrict,
    constraint fk_offer_supplier foreign key (supplier_id) references supplier (id) on delete restrict,
    constraint fk_offer_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_offer_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table offer is
    'Offerte dei fornitori invitati: una per coppia richiesta/fornitore, con validità dichiarata';
comment on column offer.valid_until is
    'Ultimo giorno di validità dell''offerta: obbligatorio alla presentazione, non è uno stato';
comment on column offer.currency is
    'Valuta ISO 4217 dell''offerta, unica e uguale a quella configurata dall''applicazione';

create index idx_offer_rfq_id on offer (rfq_id);
create index idx_offer_supplier_id on offer (supplier_id);

-- L'invariante "al più un'offerta selezionata per richiesta" non è esprimibile con JPA: vive qui.
-- È la seconda difesa contro due aggiudicazioni simultanee, insieme al version della richiesta.
create unique index uq_offer_selected_per_rfq on offer (rfq_id) where status = 'SELECTED';

create table offer_line (
    id             uuid                     not null,
    offer_id       uuid                     not null,
    rfq_line_id    uuid                     not null,
    unit_price     numeric(19,4)            not null,
    lead_time_days integer                  not null,
    note           varchar(500),
    created_at     timestamp with time zone not null,
    updated_at     timestamp with time zone not null,
    created_by     uuid,
    updated_by     uuid,
    constraint pk_offer_line primary key (id),
    -- Una riga della richiesta viene quotata una volta sola nella stessa offerta.
    constraint uq_offer_line_rfq_line unique (offer_id, rfq_line_id),
    constraint ck_offer_line_unit_price check (unit_price > 0),
    constraint ck_offer_line_lead_time check (lead_time_days >= 0),
    constraint fk_offer_line_offer foreign key (offer_id) references offer (id) on delete restrict,
    constraint fk_offer_line_rfq_line foreign key (rfq_line_id) references rfq_line (id) on delete restrict,
    constraint fk_offer_line_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_offer_line_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table offer_line is
    'Righe di un''offerta: prezzo unitario e tempi per una riga della richiesta di offerta';
comment on column offer_line.lead_time_days is
    'Giorni di consegna dichiarati dal fornitore per questa riga (interi, anche zero)';

create index idx_offer_line_offer_id on offer_line (offer_id);
create index idx_offer_line_rfq_line_id on offer_line (rfq_line_id);
