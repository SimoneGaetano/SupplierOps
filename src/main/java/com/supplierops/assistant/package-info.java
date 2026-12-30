/**
 * Modulo <strong>assistente in sola lettura</strong>: un pannello conversazionale nella SPA che
 * risponde su dati reali citando i documenti, senza poter cambiare nulla.
 *
 * <p>La sola lettura è una proprietà <strong>per costruzione</strong>, non una raccomandazione nel
 * prompt: il modulo non espone alcun caso d'uso di scrittura. Gli strumenti a disposizione del
 * modello sono funzioni tipizzate che leggono attraverso i service pubblici degli altri moduli con
 * l'identità dell'utente ({@code CurrentActor}), quindi permessi e ambito dei record sono applicati
 * dal server esattamente come per qualunque chiamata HTTP. Un'operazione che non esiste come
 * strumento non può essere eseguita, nemmeno se il modello la chiede.</p>
 *
 * <p>Il modello è un servizio esterno qualunque (protocollo OpenAI-compatibile: Groq, Gemini,
 * OpenAI, Ollama locale) chiamato via HTTP con {@code RestClient}: nessuna dipendenza nuova,
 * nessuna chiave nel browser. La conversazione vive solo in memoria nella sessione del browser:
 * niente tabelle, niente migrazioni, niente scritture sul database.</p>
 *
 * <p>La conoscenza del dominio entra in un digest breve e versionato letto dal classpath
 * ({@code assistant/domain-digest.md}); le citazioni sono verificate lato server contro i soli
 * record restituiti dagli strumenti in quel turno, così il modello non può inventare né
 * identificativi né collegamenti.</p>
 */
package com.supplierops.assistant;
