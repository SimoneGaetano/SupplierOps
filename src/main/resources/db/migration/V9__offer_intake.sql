-- V9 — provenienza dell'offerta: intake assistito da documento commerciale.
--
-- Due colonne nuove su offer e nessuna tabella nuova:
--   * source           : MANUAL (registrata da un operatore) oppure INTAKE (creata dall'endpoint
--                        di intake a partire dai dati estratti da un documento);
--   * intake_reference : chiave di idempotenza della chiamata di intake (hash SHA-256 del
--                        documento), unica e nulla per le offerte registrate a mano.
--
-- Le offerte già presenti restano MANUAL: il default valorizza le righe esistenti senza
-- richiedere una migrazione dei dati.

alter table offer add column source varchar(20) not null default 'MANUAL';
alter table offer add column intake_reference varchar(64);

alter table offer
    add constraint ck_offer_source check (source in ('MANUAL', 'INTAKE')),
    -- Un'offerta creata dall'intake porta sempre la chiave che l'ha prodotta e un'offerta
    -- registrata a mano non ne ha: le due metà della regola viaggiano insieme, così una bozza
    -- non può dichiarare una provenienza senza la relativa tracciabilità.
    add constraint ck_offer_intake_reference check (
        (source = 'INTAKE' and intake_reference is not null)
        or (source = 'MANUAL' and intake_reference is null)
    );

-- La stessa chiave non può produrre due offerte: un retry dello stesso documento rilegge quella
-- esistente invece di duplicarla. È l'ultima difesa contro due chiamate simultanee.
create unique index uq_offer_intake_reference on offer (intake_reference);

comment on column offer.source is
    'Provenienza dell''offerta: MANUAL (registrata dall''operatore) o INTAKE (creata da un documento)';
comment on column offer.intake_reference is
    'Chiave di idempotenza dell''intake (SHA-256 del documento): unica, valorizzata solo per le offerte di intake';