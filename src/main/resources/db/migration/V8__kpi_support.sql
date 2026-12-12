-- V8 — dati di supporto per gli indicatori di performance dei fornitori.
--
-- Due colonne nuove, nessuna tabella:
--   * purchase_order_line.lead_time_days_snapshot : giorni di consegna promessi, copiati dalla
--     riga d'offerta alla creazione dell'ordine;
--   * purchase_order.cancelled_at                 : istante dell'annullamento.
--
-- Perché lo snapshot dei tempi: la data promessa di un ordine è "approvato il" più i giorni
-- dichiarati dal fornitore quando l'ordine è nato. Rileggerli dall'offerta dopo la selezione
-- legherebbe il documento a un valore che può cambiare, mentre l'ordine è un impegno.
--
-- Gli ordini nascono solo dall'API, che valorizza sempre il nuovo campo. La colonna viene aggiunta
-- con un default temporaneo, per non rompere le righe già presenti in un database di sviluppo, e il
-- default viene rimosso subito dopo: un inserimento che dimentichi il valore deve fallire, non
-- produrre uno zero silenzioso.

alter table purchase_order_line
    add column lead_time_days_snapshot integer not null default 0;

alter table purchase_order_line
    alter column lead_time_days_snapshot drop default;

alter table purchase_order_line
    add constraint ck_purchase_order_line_lead_time check (lead_time_days_snapshot >= 0);

comment on column purchase_order_line.lead_time_days_snapshot is
    'Giorni di consegna promessi, copiati dalla riga d''offerta alla creazione: base della data promessa';

alter table purchase_order
    add column cancelled_at timestamp with time zone;

comment on column purchase_order.cancelled_at is
    'Istante dell''annullamento: valorizzato dalla transizione a CANCELLED, nullo negli altri stati';
