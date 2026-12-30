# SupplierOps — digest del dominio (v1)

Ruoli: ADMIN (utenti e accessi, nessuna scrittura di dominio), PROCUREMENT_MANAGER (tutto il
procurement, approva gli ordini), BUYER (solo i documenti che ha creato), VIEWER (sola lettura).
L'ambito vale per RFQ, offerte, ordini, consegne e incidenti; fornitori, prodotti e KPI sono
condivisi.

RFQ: DRAFT → SENT → CLOSED → AWARDED; CANCELLED da DRAFT, SENT o CLOSED; AWARDED e CANCELLED
finali. In DRAFT si modificano righe, fornitori invitati e scadenza; da SENT non più. Non esiste
chiusura automatica alla scadenza: serve l'azione esplicita di chiusura. AWARDED nasce solo
selezionando un'offerta SUBMITTED che copre tutte le righe.

Offerta: DRAFT → SUBMITTED → SELECTED o REJECTED; DRAFT/SUBMITTED → WITHDRAWN; SELECTED, REJECTED e
WITHDRAWN sono finali. Una offerta per coppia RFQ + fornitore. SUBMITTED richiede una riga per ogni
riga della RFQ, prezzi > 0, valuta EUR, RFQ in SENT e non scaduta. La validità (validUntil) non è
uno stato: un'offerta scaduta non si seleziona (offer_expired). La selezione è dell'offerta intera
e porta le altre offerte SUBMITTED a REJECTED.

Ordine: nasce solo da un'offerta SELECTED, uno per offerta (order_already_exists). Approvazione:
DRAFT → PENDING_APPROVAL → APPROVED o REJECTED; CANCELLED da DRAFT, PENDING_APPROVAL o APPROVED
solo se non esistono consegne (order_has_deliveries); REJECTED richiede una motivazione; REJECTED e
CANCELLED sono finali. APPROVED richiede un PROCUREMENT_MANAGER diverso da chi ha creato l'ordine:
l'auto-approvazione è rifiutata (self_approval_forbidden). Adempimento, derivato dalle quantità e
non scrivibile: NOT_STARTED → PARTIALLY_RECEIVED → RECEIVED. Le righe d'ordine sono uno snapshot
dei valori dell'offerta: modifiche successive a offerta o catalogo non li cambiano. I totali li
calcola il server.

Consegne: solo su ordini APPROVED (order_not_deliverable); la quantità cumulata per riga non supera
l'ordinata (quantity_exceeds_ordered); una consegna non si annulla.

Incidenti: OPEN → RESOLVED o REJECTED, la chiusura richiede una nota (resolution_note_required).
Tipi: LATE_DELIVERY, SHORT_QUANTITY, DAMAGED_GOODS, WRONG_ITEM, OTHER. Non cambiano le quantità
ricevute né lo stato dell'ordine.

KPI per fornitore, finestra su data di approvazione (default ultimi 90 giorni):
onTimeDeliveryRate = ordini RECEIVED consegnati entro approvazione + massimo dei tempi promessi /
ordini RECEIVED; fillRate = quantità ricevute / quantità ordinate sugli ordini approvati con almeno
una consegna; averageLeadTimeDays = giorni fra approvazione e prima consegna / ordini con almeno una
consegna; incidentRate = incidenti degli ordini approvati / ordini approvati. Denominatore zero
significa valore null, cioè "nessun dato", mai 0. Nessuna classifica: ordine solo per nome fornitore.

Altro: nessuna cancellazione fisica (si usa active=false); SKU e partita IVA unici; il catalogo non
ha prezzi, il prezzo vive solo nell'offerta; valuta unica EUR. Errori frequenti: validation_failed
400, unauthorized 401, access_denied 403, not_found 404, invalid_state_transition 409,
version_conflict 409 (documento modificato nel frattempo), offer_not_selected.
