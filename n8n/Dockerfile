# syntax=docker/dockerfile:1

# =====================================================================
# Istanza n8n per la prova locale dell'intake (non è la demo pubblica:
# sulla demo l'intake resta disattivato).
#
# Parte dall'immagine ufficiale bloccata sulla versione verificata in locale
# (2.17.7) e copia la cartella n8n/ in /files: prompt canonico, schema JSON,
# cinque PDF di esempio, estrazioni canoniche (allowlist) e workflow esportato.
# Il filesystem del container è effimero: i dati di n8n (workflow, esecuzioni,
# utenti) vivono nel database configurato con DB_TYPE.
# =====================================================================
FROM n8nio/n8n:2.17.7

USER root

COPY prompts /files/prompts
COPY schema /files/schema
COPY samples /files/samples
COPY replay /files/replay
COPY workflows /files/workflows

# I file servono in lettura al processo n8n (utente node dell'immagine).
RUN chmod -R a+rX /files

USER node

# Valori di default che il workflow richiede: la cartella vista dai nodi, la
# lettura delle variabili d'ambiente e del modulo crypto nel Code node. La porta
# 10000 è quella che Render si aspetta per un web service Docker.
ENV SUPPLIEROPS_INTAKE_DIR=/files \
    N8N_RESTRICT_FILE_ACCESS_TO=/files \
    N8N_BLOCK_ENV_ACCESS_IN_NODE=false \
    NODE_FUNCTION_ALLOW_BUILTIN=crypto \
    N8N_PORT=10000

EXPOSE 10000
