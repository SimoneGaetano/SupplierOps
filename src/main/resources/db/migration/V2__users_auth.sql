-- V2 — identità e sessioni di SupplierOps.
--
-- Tre tabelle:
--   * app_user      : utenti con credenziali (hash BCrypt) e ruoli multipli;
--   * user_roles    : assegnazione dei ruoli (PK composta, più ruoli per utente);
--   * refresh_token : sessioni con refresh token opaco, salvato solo come hash SHA-256.
--
-- Regole comuni:
--   * chiavi primarie UUID generati dall'applicazione;
--   * tutte le foreign key sono ON DELETE RESTRICT: nessuna cancellazione fisica;
--   * le colonne di esito (revoked_at, revoked_reason, replaced_by_token_id, last_used_at)
--     sono nullable e vengono valorizzate solo nella transizione corrispondente;
--   * il confronto delle email è case-insensitive tramite indice unico su lower(email).

create table app_user (
    id            uuid                     not null,
    email         varchar(320)             not null,
    password_hash varchar(60)              not null,
    full_name     varchar(150)             not null,
    active        boolean                  not null,
    created_at    timestamp with time zone not null,
    updated_at    timestamp with time zone not null,
    created_by    uuid,
    updated_by    uuid,
    constraint pk_app_user primary key (id),
    -- created_by è nullabile: il primo amministratore nasce dal bootstrap, senza un utente
    -- autenticato che lo crei. La FK impedisce di riferire un utente inesistente.
    constraint fk_app_user_created_by foreign key (created_by) references app_user (id) on delete restrict,
    constraint fk_app_user_updated_by foreign key (updated_by) references app_user (id) on delete restrict
);

comment on table app_user is 'Utenti dell''applicazione con credenziali e stato di attività';
comment on column app_user.email is 'Email normalizzata in minuscolo; unicità case-insensitive tramite indice su lower(email)';

create unique index uq_app_user_email on app_user (lower(email));

create table user_roles (
    user_id uuid        not null,
    role    varchar(40) not null,
    constraint pk_user_roles primary key (user_id, role),
    constraint fk_user_roles_user foreign key (user_id) references app_user (id) on delete restrict,
    constraint ck_user_roles_role check (role in ('ADMIN', 'PROCUREMENT_MANAGER', 'BUYER', 'VIEWER'))
);

comment on table user_roles is 'Ruoli assegnati agli utenti: un utente può averne più di uno';

create table refresh_token (
    id                   uuid                     not null,
    user_id              uuid                     not null,
    token_hash           varchar(64)              not null,
    family_id            uuid                     not null,
    issued_at            timestamp with time zone not null,
    expires_at           timestamp with time zone not null,
    revoked_at           timestamp with time zone,
    revoked_reason       varchar(32),
    replaced_by_token_id uuid,
    last_used_at         timestamp with time zone,
    constraint pk_refresh_token primary key (id),
    constraint uq_refresh_token_token_hash unique (token_hash),
    constraint fk_refresh_token_user foreign key (user_id) references app_user (id) on delete restrict,
    constraint fk_refresh_token_replaced_by foreign key (replaced_by_token_id) references refresh_token (id) on delete restrict,
    constraint ck_refresh_token_revoked_reason check (revoked_reason in
        ('ROTATED', 'LOGOUT', 'PASSWORD_CHANGED', 'REUSE_DETECTED', 'USER_DISABLED')),
    -- Una revoca è sempre completa: data e motivo sono valorizzati insieme oppure nessuno dei due.
    constraint ck_refresh_token_revocation check ((revoked_at is null) = (revoked_reason is null)),
    -- La scadenza non può precedere l'emissione. La rotazione mantiene la scadenza della famiglia,
    -- così la finestra di 7 giorni non si estende con i rinnovi.
    constraint ck_refresh_token_expiry check (expires_at > issued_at)
);

comment on table refresh_token is 'Refresh token opachi: in database solo l''hash SHA-256, una riga per sessione/dispositivo';

create index idx_refresh_token_user_id on refresh_token (user_id);
create index idx_refresh_token_family_id on refresh_token (family_id);
create index idx_refresh_token_expires_at on refresh_token (expires_at);
