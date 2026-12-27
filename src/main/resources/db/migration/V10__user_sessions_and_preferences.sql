-- V10 — sessioni attive, profilo e preferenze utente.
--
-- Aggiunge i metadati minimi ai refresh token (user_agent) per poter
-- etichettare le sessioni attive nell'interfaccia, e introduce la
-- tabella user_preferences per le preferenze persistite (tema, barra
-- laterale, righe per pagina).
--
-- Regole comuni con le migrazioni precedenti:
--   * chiavi primarie UUID generati dall'applicazione;
--   * foreign key ON DELETE RESTRICT;
--   * le colonne di audit sono valorizzate dal listener JPA.

-- user_agent del browser/client che ha aperto la sessione: mai esposto
-- in chiaro nelle API, serve solo a etichettare la sessione (dispositivo/browser).
alter table refresh_token
    add column user_agent varchar(255);

-- Estende i motivi di revoca con la revoca esplicita richiesta dall'utente
-- (singola sessione o "tutti gli altri dispositivi").
alter table refresh_token
    drop constraint ck_refresh_token_revoked_reason;
alter table refresh_token
    add constraint ck_refresh_token_revoked_reason check (revoked_reason in
        ('ROTATED', 'LOGOUT', 'PASSWORD_CHANGED', 'REUSE_DETECTED', 'USER_DISABLED', 'REVOKED'));

create table user_preferences (
    id                   uuid                     not null,
    user_id              uuid                     not null,
    theme                varchar(20)              not null,
    sidebar_collapsed    boolean                  not null,
    default_page_size    integer                  not null,
    created_at           timestamp with time zone not null,
    updated_at           timestamp with time zone not null,
    created_by           uuid,
    updated_by           uuid,
    constraint pk_user_preferences primary key (id),
    constraint uq_user_preferences_user unique (user_id),
    constraint fk_user_preferences_user foreign key (user_id) references app_user (id) on delete restrict,
    constraint ck_user_preferences_theme check (theme in ('LIGHT', 'DARK', 'SYSTEM')),
    constraint ck_user_preferences_page_size check (default_page_size in (10, 20, 50))
);

comment on table user_preferences is 'Preferenze persistite dell''utente (tema, barra laterale, righe per pagina): una riga per utente';
comment on column user_preferences.theme is 'Preferenza di aspetto: LIGHT, DARK o SYSTEM (segue il sistema operativo)';
comment on column user_preferences.sidebar_collapsed is 'Barra laterale compressa (solo icone) oppure espansa';
comment on column user_preferences.default_page_size is 'Numero di righe per pagina di default negli elenchi: 10, 20 o 50';

create index idx_user_preferences_user_id on user_preferences (user_id);
