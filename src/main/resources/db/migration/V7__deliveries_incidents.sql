-- V7 — consegne e incidenti: quanto è arrivato davvero e cosa è andato storto.
--
-- Tre tabelle nuove:
--   * delivery      : una consegna registrata contro un ordine approvato (totale o parziale);
--   * delivery_line : quantità consegnata per riga d'ordine, con nota facoltativa;
--   * incident      : contestazione collegata a un ordine e, quando serve, a consegna o riga.
--
-- Regole comuni:
--   * chiavi primarie UUID generate dall'applicazione;
--   * tutte le foreign key sono ON DELETE RESTRICT: una consegna e un incidente entrano nello
--     storico e non si cancellano (una consegna sbagliata si documenta con un incidente);
--   * colonne di audit valorizzate dall'applicazione con l'utente autenticato;
--   * il vincolo sulla somma delle consegne non è esprimibile riga per riga: qui si impone solo
--     ciò che il database sa verificare (quantità positiva, riga quotata una volta per consegna),
--     mentre il limite cumulato resta nel service, che lavora con l'ordine bloccato.

create table delivery (
    id                uuid                     not null,
    purchase_order_id uuid                     not null,
    delivered_at      timestamp with time zone not null,
    received_by       uuid                     not null,
    note              varchar(1000),
    created_at        timestamp with time zone not null,
    updated_at        timestamp with time zone not null,
    created_by        uuid,
    updated_by        uuid,
    constraint pk_delivery primary key (id),
    -- Una consegna può arrivare solo su un ordine esistente, e l'ordine non si cancella finché
    -- esiste una consegna che lo riguarda.
    constraint fk_delivery_order
        foreign key (purchase_order_id) references purchase_order (id) on delete restrict,
    constraint fk_delivery_received_by
        foreign key (received_by) references app_user (id) on delete restrict,
    constraint fk_delivery_created_by
        foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_delivery_updated_by
        foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table delivery is
    'Consegne registrate contro un ordine approvato: totali o parziali, mai annullabili';
comment on column delivery.delivered_at is
    'Istante in cui la consegna è stata registrata, letto dall''orologio dell''applicazione';
comment on column delivery.received_by is
    'Utente autenticato che ha registrato la consegna: lo decide il server, non il payload';

create index idx_delivery_order_id on delivery (purchase_order_id);
create index idx_delivery_delivered_at on delivery (delivered_at);

create table delivery_line (
    id                     uuid                     not null,
    delivery_id            uuid                     not null,
    purchase_order_line_id uuid                     not null,
    quantity_delivered     numeric(18,4)            not null,
    note                   varchar(500),
    created_at             timestamp with time zone not null,
    updated_at             timestamp with time zone not null,
    created_by             uuid,
    updated_by             uuid,
    constraint pk_delivery_line primary key (id),
    -- La stessa riga d'ordine compare una volta sola nella stessa consegna: due righe da sommare
    -- sarebbero una registrazione ambigua.
    constraint uq_delivery_line_order_line unique (delivery_id, purchase_order_line_id),
    -- Una quantità nulla o negativa non è una consegna parziale: è un errore di registrazione.
    constraint ck_delivery_line_quantity check (quantity_delivered > 0),
    constraint fk_delivery_line_delivery
        foreign key (delivery_id) references delivery (id) on delete restrict,
    constraint fk_delivery_line_order_line
        foreign key (purchase_order_line_id) references purchase_order_line (id) on delete restrict,
    constraint fk_delivery_line_created_by
        foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_delivery_line_updated_by
        foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table delivery_line is
    'Righe di consegna: quantità arrivata per una riga d''ordine, con nota facoltativa';
comment on column delivery_line.quantity_delivered is
    'Quantità di questa consegna; il limite cumulato è verificato sull''ordine bloccato';

create index idx_delivery_line_delivery_id on delivery_line (delivery_id);
create index idx_delivery_line_order_line_id on delivery_line (purchase_order_line_id);

create table incident (
    id                uuid                     not null,
    purchase_order_id uuid                     not null,
    delivery_id       uuid,
    delivery_line_id  uuid,
    type              varchar(24)              not null,
    status            varchar(16)              not null,
    description       varchar(2000)            not null,
    opened_by         uuid                     not null,
    opened_at         timestamp with time zone not null,
    resolved_by       uuid,
    resolved_at       timestamp with time zone,
    resolution_note   varchar(1000),
    created_at        timestamp with time zone not null,
    updated_at        timestamp with time zone not null,
    created_by        uuid,
    updated_by        uuid,
    constraint pk_incident primary key (id),
    constraint ck_incident_type
        check (type in ('LATE_DELIVERY', 'SHORT_QUANTITY', 'DAMAGED_GOODS', 'WRONG_ITEM', 'OTHER')),
    constraint ck_incident_status check (status in ('OPEN', 'RESOLVED', 'REJECTED')),
    -- Una contestazione senza testo non documenta nulla.
    constraint ck_incident_description check (length(btrim(description)) > 0),
    -- Chiuso significa che esistono chi ha chiuso, quando e la nota: lo stato e i campi di esito
    -- non possono raccontare cose diverse.
    constraint ck_incident_closed check (
        (status = 'OPEN'
            and resolved_by is null and resolved_at is null and resolution_note is null)
        or (status in ('RESOLVED', 'REJECTED')
            and resolved_by is not null and resolved_at is not null and resolution_note is not null)),
    constraint ck_incident_resolution_note
        check (resolution_note is null or length(btrim(resolution_note)) > 0),
    constraint fk_incident_order
        foreign key (purchase_order_id) references purchase_order (id) on delete restrict,
    constraint fk_incident_delivery
        foreign key (delivery_id) references delivery (id) on delete restrict,
    constraint fk_incident_delivery_line
        foreign key (delivery_line_id) references delivery_line (id) on delete restrict,
    constraint fk_incident_opened_by
        foreign key (opened_by) references app_user (id) on delete restrict,
    constraint fk_incident_resolved_by
        foreign key (resolved_by) references app_user (id) on delete restrict,
    constraint fk_incident_created_by
        foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_incident_updated_by
        foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table incident is
    'Contestazioni di procurement: non toccano quantità né stato di adempimento dell''ordine';
comment on column incident.type is
    'Natura del problema: ritardo, quantità mancante, merce danneggiata o errata, altro';
comment on column incident.status is
    'OPEN alla nascita; RESOLVED o REJECTED richiedono una nota di chiusura';
comment on column incident.resolution_note is
    'Nota obbligatoria alla chiusura: dice com''è finita la contestazione';

create index idx_incident_order_id on incident (purchase_order_id);
create index idx_incident_delivery_id on incident (delivery_id);
create index idx_incident_delivery_line_id on incident (delivery_line_id);
create index idx_incident_status on incident (status);
create index idx_incident_type on incident (type);
create index idx_incident_opened_at on incident (opened_at);
