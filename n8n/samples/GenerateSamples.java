import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Genera i PDF sintetici di prova per l'intake delle offerte.
 *
 * <p>Sono documenti inventati, con dati coerenti con il seed dimostrativo (fornitori e articoli
 * del catalogo di esempio). Servono a provare la pipeline senza usare documenti reali di nessuno.</p>
 *
 * <p>Ogni documento ha il <strong>proprio</strong> codice di impaginazione: una tabella con
 * bordi, una lettera con intestazione e dati sparsi, due colonne con i prezzi separati dalle
 * descrizioni, un documento con la validita dichiarata due volte in modo diverso, un documento con
 * un codice articolo che non esiste. Le sole funzioni condivise sono i primitivi di basso livello
 * del PDF (testo, riga, rettangolo): non c'e un template comune, ed e voluto — un'estrazione che
 * cercasse posizioni fisse non funzionerebbe su documenti veri.</p>
 *
 * <p>Uso (JDK 21, nessuna dipendenza):</p>
 * <pre>
 * java n8n/samples/GenerateSamples.java n8n/samples
 * </pre>
 */
public class GenerateSamples {

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : ".");
        Files.createDirectories(out);
        simpleTableSample(out.resolve("01-offerta-tabella-semplice.pdf"));
        letterheadSample(out.resolve("02-offerta-intestazione.pdf"));
        twoColumnsSample(out.resolve("03-offerta-due-colonne.pdf"));
        ambiguousSample(out.resolve("04-offerta-dato-ambiguo.pdf"));
        unknownSkuSample(out.resolve("05-offerta-sku-inesistente.pdf"));
        System.out.println("PDF di prova generati in " + out.toAbsolutePath());
    }

    /** Documento 1: tabella con bordi, quattro righe complete. Offerta valida. */
    private static void simpleTableSample(Path target) throws IOException {
        Page page = new Page();
        page.text(190, 788, 16, "F2", "OFFERTA COMMERCIALE");
        page.text(50, 758, 10, "F1", "Fornitore: Officina Meccanica Alfa S.r.l.");
        page.text(50, 742, 10, "F1", "P.IVA: IT11111111111");
        page.text(50, 726, 10, "F1", "Riferimento richiesta di offerta: RFQ-2026-000002");
        page.text(50, 710, 10, "F1", "Data documento: 10/12/2026");

        page.line(50, 684, 545, 684, 1);
        page.text(56, 670, 9, "F2", "Codice");
        page.text(146, 670, 9, "F2", "Descrizione");
        page.text(346, 670, 9, "F2", "Prezzo unitario");
        page.text(466, 670, 9, "F2", "Consegna");
        page.line(50, 660, 545, 660, 0.5);

        String[][] rows = {
                {"DEMO-001", "Viti M8 zincate", "1,1000 EUR", "10 giorni"},
                {"DEMO-002", "Acciaio in barre", "8,0000 EUR", "7 giorni"},
                {"DEMO-003", "Guanti da officina", "3,5000 EUR", "12 giorni"},
                {"DEMO-004", "Nastro isolante", "14,0000 EUR", "5 giorni"},
        };
        int y = 640;
        for (String[] row : rows) {
            page.text(56, y, 9, "F3", row[0]);
            page.text(146, y, 9, "F1", row[1]);
            page.text(346, y, 9, "F3", row[2]);
            page.text(466, y, 9, "F1", row[3]);
            page.line(50, y - 8, 545, y - 8, 0.5);
            y -= 22;
        }
        page.line(50, 660, 50, 560, 0.5);
        page.line(140, 660, 140, 560, 0.5);
        page.line(340, 660, 340, 560, 0.5);
        page.line(460, 660, 460, 560, 0.5);
        page.line(545, 660, 545, 560, 0.5);

        page.text(50, 520, 10, "F1", "Tutti i prezzi sono espressi in EUR, IVA esclusa.");
        page.text(50, 500, 10, "F1", "Validita dell'offerta: 31/12/2030.");
        write(target, page);
    }

    /**
     * Documento 2: lettera con intestazione, dati sparsi e un riquadro di riferimenti.
     * Il riferimento della richiesta sta nel riquadro, accanto a un riferimento interno del
     * fornitore: distinguerli e parte del lavoro dell'estrazione.
     */
    private static void letterheadSample(Path target) throws IOException {
        Page page = new Page();
        page.text(50, 782, 14, "F2", "METALLI BETA S.p.A.");
        page.text(50, 766, 9, "F1", "Via delle Industrie 12 - 25100 Brescia (BS)");
        page.text(50, 753, 9, "F1", "Tel. 030 000000 - vendite@beta.example");
        page.text(400, 782, 9, "F3", "P. IVA IT 222 222 22222");
        page.line(50, 742, 545, 742, 1);

        page.text(50, 716, 10, "F1", "Brescia, 09/12/2026");
        page.text(400, 716, 10, "F1", "Spett.le Ufficio Acquisti");
        page.text(400, 702, 10, "F1", "SupplierOps Demo");

        page.box(380, 636, 165, 46, 0.8);
        page.text(388, 670, 9, "F2", "RIFERIMENTI");
        page.text(388, 658, 8, "F3", "Vs. richiesta: RFQ-2026-000002");
        page.text(388, 646, 8, "F3", "Nostro rif.: OFF-2026-114");

        page.text(50, 672, 10, "F1", "Oggetto: risposta alla Vs. richiesta di offerta");
        page.text(50, 640, 10, "F1",
                "Con riferimento alla Vs. richiesta, con la presente offriamo quanto segue:");

        String[][] articles = {
                {"DEMO-001", "Viti M8 zincate", "1,1500", "10"},
                {"DEMO-002", "Acciaio in barre", "8,2000", "8"},
                {"DEMO-003", "Guanti da officina", "3,6000", "12"},
                {"DEMO-004", "Nastro isolante", "14,3000", "4"},
        };
        int y = 606;
        for (String[] article : articles) {
            page.text(60, y, 10, "F1", article[0] + " - " + article[1]);
            page.text(80, y - 12, 9, "F1",
                    "prezzo unitario EUR " + article[2] + ", consegna " + article[3] + " giorni");
            y -= 38;
        }

        page.text(50, 430, 10, "F1", "Condizioni: resa franco nostro magazzino, IVA esclusa.");
        page.text(50, 414, 10, "F1", "Tutti i prezzi si intendono in EURO (EUR).");
        page.text(50, 398, 10, "F1", "L'offerta resta valida fino al 31/12/2030.");
        page.text(50, 356, 10, "F1", "Distinti saluti");
        page.text(50, 342, 10, "F2", "Metalli Beta S.p.A.");
        write(target, page);
    }

    /**
     * Documento 3: due colonne. A sinistra codici e descrizioni, a destra prezzi e giorni; le
     * condizioni economiche stanno in un riquadro separato.
     */
    private static void twoColumnsSample(Path target) throws IOException {
        Page page = new Page();
        page.text(50, 790, 14, "F2", "OFFERTA N. 2026/077");
        page.text(50, 766, 10, "F1", "Forniture Gamma S.r.l.");
        page.text(50, 752, 10, "F1", "P.IVA IT33333333333");
        page.text(50, 738, 10, "F1", "Riferimento: RFQ-2026-000002");

        page.text(50, 704, 9, "F2", "ARTICOLO E DESCRIZIONE");
        page.text(336, 704, 9, "F2", "PREZZO EUR    GIORNI");
        page.line(50, 696, 545, 696, 0.8);
        page.line(320, 560, 320, 700, 0.8);

        String[][] rows = {
                {"DEMO-001  Viti M8 zincate", "1,2500", "9"},
                {"DEMO-002  Acciaio in barre", "8,4000", "6"},
                {"DEMO-003  Guanti da officina", "3,9000", "14"},
                {"DEMO-004  Nastro isolante", "14,8000", "3"},
        };
        int y = 676;
        for (String[] row : rows) {
            page.text(50, y, 9, "F3", row[0]);
            page.text(336, y, 9, "F3", row[1]);
            page.text(470, y, 9, "F3", row[2]);
            y -= 20;
        }

        page.text(50, 596, 9, "F1",
                "Le descrizioni sono nella colonna di sinistra; prezzi unitari e giorni di");
        page.text(50, 584, 9, "F1",
                "consegna sono nella colonna di destra, nello stesso ordine dall'alto.");

        page.box(330, 470, 215, 72, 0.8);
        page.text(338, 528, 9, "F2", "CONDIZIONI ECONOMICHE");
        page.text(338, 512, 9, "F3", "Valuta: EUR");
        page.text(338, 498, 9, "F3", "Validita: 31/12/2030");
        page.text(338, 484, 9, "F3", "IVA esclusa");
        page.text(50, 470, 9, "F1", "Pagamento: 30 giorni data fattura.");
        write(target, page);
    }

    /**
     * Documento 4: dati coerenti tranne la validita, dichiarata due volte con date diverse (nel
     * riquadro delle condizioni e nelle note finali). L'estrazione corretta riporta il campo come
     * non determinato e lo dichiara fra i problemi; il rifiuto arriva dal contratto stretto.
     */
    private static void ambiguousSample(Path target) throws IOException {
        Page page = new Page();
        page.text(210, 788, 16, "F2", "OFFERTA ECONOMICA");
        page.text(50, 756, 10, "F1", "Fornitore: Officina Meccanica Alfa S.r.l.");
        page.text(50, 740, 10, "F1", "P.IVA: IT11111111111");
        page.text(50, 724, 10, "F1", "Riferimento richiesta di offerta: RFQ-2026-000002");

        page.text(50, 690, 9, "F2", "Articolo");
        page.text(220, 690, 9, "F2", "Descrizione");
        page.text(420, 690, 9, "F2", "Prezzo unitario");
        page.line(50, 682, 545, 682, 0.8);

        String[][] rows = {
                {"DEMO-001", "Viti M8 zincate", "1,2200"},
                {"DEMO-002", "Acciaio in barre", "8,0500"},
                {"DEMO-003", "Guanti da officina", "3,4500"},
                {"DEMO-004", "Nastro isolante", "14,1000"},
        };
        int y = 664;
        for (String[] row : rows) {
            page.text(50, y, 9, "F3", row[0]);
            page.text(220, y, 9, "F1", row[1]);
            page.text(420, y, 9, "F3", row[2]);
            y -= 18;
        }
        page.line(50, 592, 545, 592, 0.8);
        page.text(50, 578, 9, "F1",
                "Prezzi in EUR, IVA esclusa. Consegna in 9 giorni per tutte le voci.");

        page.box(50, 470, 260, 70, 0.8);
        page.text(58, 528, 9, "F2", "CONDIZIONI ECONOMICHE");
        page.text(58, 512, 9, "F1", "Pagamento: 60 giorni data fattura.");
        page.text(58, 496, 9, "F1", "Validita dell'offerta: 31/12/2030");
        page.text(58, 480, 9, "F1", "Resa: franco destino.");

        page.text(50, 430, 10, "F2", "Note finali");
        page.text(50, 414, 10, "F1", "L'offerta si intende valida fino al 31/12/2031.");
        page.text(50, 398, 10, "F1",
                "Prezzi soggetti a conferma della disponibilita a magazzino.");
        write(target, page);
    }

    /**
     * Documento 5: come il primo per impaginazione, ma una riga cita un codice articolo che non
     * esiste fra quelli richiesti e l'ultimo articolo della richiesta non e quotato.
     */
    private static void unknownSkuSample(Path target) throws IOException {
        Page page = new Page();
        page.text(200, 786, 15, "F2", "LISTINO OFFERTA");
        page.text(50, 754, 10, "F1", "Metalli Beta S.p.A.");
        page.text(50, 738, 10, "F1", "Partita IVA IT22222222222");
        page.text(50, 722, 10, "F1", "Richiesta: RFQ-2026-000002");
        page.text(50, 706, 10, "F1", "Data: 11/12/2026");

        page.line(50, 676, 545, 676, 1);
        page.text(56, 662, 9, "F2", "Codice");
        page.text(180, 662, 9, "F2", "Articolo");
        page.text(400, 662, 9, "F2", "Prezzo unitario");
        page.text(500, 662, 9, "F2", "Giorni");
        page.line(50, 652, 545, 652, 0.5);

        String[][] rows = {
                {"DEMO-001", "Viti M8 zincate", "1,2000", "9"},
                {"DEMO-002", "Acciaio in barre", "8,1000", "7"},
                {"DEMO-005", "Rondelle piane M8", "4,5000", "11"},
        };
        int y = 632;
        for (String[] row : rows) {
            page.text(56, y, 9, "F3", row[0]);
            page.text(180, y, 9, "F1", row[1]);
            page.text(400, y, 9, "F3", row[2]);
            page.text(500, y, 9, "F3", row[3]);
            y -= 20;
        }
        page.line(50, y + 8, 545, y + 8, 0.5);
        page.text(50, 540, 10, "F1",
                "Prezzi in EUR. Validita: 31/12/2030. Consegna franco nostro magazzino.");
        write(target, page);
    }

    // --- primitivi del PDF: testo, linee e rettangoli su una pagina A4 -------------------------

    /** Contenuto di una pagina: una sequenza di istruzioni di disegno PDF. */
    private static final class Page {

        private final StringBuilder content = new StringBuilder();

        /** Testo a posizione assoluta; {@code font} e uno dei tre font registrati (F1, F2, F3). */
        void text(double x, double y, double size, String font, String text) {
            content.append("BT /").append(font).append(' ').append(number(size))
                    .append(" Tf 1 0 0 1 ").append(number(x)).append(' ').append(number(y))
                    .append(" Tm (").append(escape(text)).append(") Tj ET\n");
        }

        void line(double x1, double y1, double x2, double y2, double width) {
            content.append(number(width)).append(" w ").append(number(x1)).append(' ')
                    .append(number(y1)).append(" m ").append(number(x2)).append(' ')
                    .append(number(y2)).append(" l S\n");
        }

        void box(double x, double y, double width, double height, double strokeWidth) {
            content.append(number(strokeWidth)).append(" w ").append(number(x)).append(' ')
                    .append(number(y)).append(' ').append(number(width)).append(' ')
                    .append(number(height)).append(" re S\n");
        }
    }

    /** Scrive il file: catalogo, pagina, tre font, flusso di contenuto, tabella xref, trailer. */
    private static void write(Path target, Page page) throws IOException {
        byte[] stream = page.content.toString().getBytes(StandardCharsets.ISO_8859_1);
        List<byte[]> objects = new ArrayList<>();
        objects.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        objects.add(ascii("<< /Type /Pages /Kids [3 0 R] /Count 1 >>"));
        objects.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                + "/Resources << /Font << /F1 4 0 R /F2 5 0 R /F3 6 0 R >> >> "
                + "/Contents 7 0 R >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica "
                + "/Encoding /WinAnsiEncoding >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold "
                + "/Encoding /WinAnsiEncoding >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Courier "
                + "/Encoding /WinAnsiEncoding >>"));
        ByteArrayOutputStream streamObject = new ByteArrayOutputStream();
        streamObject.write(ascii("<< /Length " + stream.length + " >>\nstream\n"));
        streamObject.write(stream);
        streamObject.write(ascii("\nendstream"));
        objects.add(streamObject.toByteArray());

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        pdf.write(ascii("%PDF-1.4\n"));
        List<Integer> offsets = new ArrayList<>();
        for (int index = 0; index < objects.size(); index++) {
            offsets.add(pdf.size());
            pdf.write(ascii((index + 1) + " 0 obj\n"));
            pdf.write(objects.get(index));
            pdf.write(ascii("\nendobj\n"));
        }
        int xrefOffset = pdf.size();
        pdf.write(ascii("xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n"));
        for (int offset : offsets) {
            pdf.write(ascii(String.format("%010d 00000 n \n", offset)));
        }
        pdf.write(ascii("trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n"
                + xrefOffset + "\n%%EOF\n"));
        Files.write(target, pdf.toByteArray());
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static String number(double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /** Nel testo di un PDF parentesi e barra rovesciata sono caratteri speciali. */
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }
}


