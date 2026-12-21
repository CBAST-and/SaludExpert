package com.saludxpert.ui;

import com.saludxpert.dominio.CitaDetalle;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * Renders an appointment list as a printable PDF: the export of the agenda
 * screens. It only formats data that the caller already read through a service,
 * so it applies no permissions of its own.
 */
public final class AgendaPdf {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final PDType1Font HELVETICA = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDType1Font HELVETICA_BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final PDType1Font COURIER = new PDType1Font(Standard14Fonts.FontName.COURIER);

    private static final float MARGEN = 48;
    private static final float ANCHO_COLUMNA_HORA = 6;
    private static final float ANCHO_COLUMNA_PACIENTE = 24;
    private static final float ANCHO_COLUMNA_DOCTOR = 21;
    private static final float ANCHO_COLUMNA_ESPECIALIDAD = 21;

    private AgendaPdf() {
    }

    /**
     * Writes the appointment list of one day as a PDF.
     *
     * @param destino file to create (overwritten if it exists)
     * @param fecha   day the list belongs to
     * @param titulo  heading, for example "Agenda del doctor"
     * @param citas   appointments to print, in display order
     * @throws IOException if the file cannot be written
     */
    public static void escribir(final Path destino, final LocalDate fecha, final String titulo,
            final List<CitaDetalle> citas) throws IOException {
        try (PDDocument documento = new PDDocument()) {
            final Escritor escritor = new Escritor(documento);
            escritor.texto("SaludXpert", HELVETICA_BOLD, 18, 22);
            escritor.texto(titulo, HELVETICA_BOLD, 13, 18);
            escritor.texto("Fecha: " + FECHA.format(fecha), HELVETICA, 11, 24);
            escritor.texto(fila("Hora", "Paciente", "Doctor", "Especialidad", "Estado"), COURIER, 9, 14);
            for (final CitaDetalle cita : citas) {
                escritor.texto(fila(
                        HORA.format(cita.cita().hora()),
                        cita.pacienteNombre(),
                        cita.doctorNombre(),
                        cita.especialidad(),
                        cita.cita().estado().etiqueta()), COURIER, 9, 12);
            }
            escritor.texto("", COURIER, 9, 12);
            escritor.texto(citas.size() + (citas.size() == 1 ? " cita" : " citas")
                    + " · Generado el " + FECHA_HORA.format(LocalDateTime.now()), HELVETICA, 9, 12);
            escritor.fin();
            documento.save(destino.toFile());
        }
    }

    /** Fixed-width row so the Courier columns line up. */
    private static String fila(final String hora, final String paciente, final String doctor,
            final String especialidad, final String estado) {
        return columna(hora, ANCHO_COLUMNA_HORA) + columna(paciente, ANCHO_COLUMNA_PACIENTE)
                + columna(doctor, ANCHO_COLUMNA_DOCTOR) + columna(especialidad, ANCHO_COLUMNA_ESPECIALIDAD)
                + sanear(estado);
    }

    /** Pads or cuts a value to a fixed number of characters. */
    private static String columna(final String valor, final float ancho) {
        final int caracteres = (int) ancho;
        final String limpio = sanear(valor == null ? "" : valor);
        if (limpio.length() >= caracteres) {
            return limpio.substring(0, caracteres - 1) + " ";
        }
        return limpio + " ".repeat(caracteres - limpio.length());
    }

    /**
     * Replaces characters the standard fonts cannot draw (WinAnsi covers
     * Spanish) so the export never fails because of a name.
     */
    private static String sanear(final String texto) {
        final StringBuilder limpio = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            final char c = texto.charAt(i);
            limpio.append(c >= ' ' && c <= '\u00FF' ? c : '?');
        }
        return limpio.toString();
    }

    /** Adds text line by line, starting a new page when the current one is full. */
    private static final class Escritor {

        private final PDDocument documento;
        private PDPageContentStream contenido;
        private float y;

        Escritor(final PDDocument documento) throws IOException {
            this.documento = documento;
            nuevaPagina();
        }

        private void nuevaPagina() throws IOException {
            if (contenido != null) {
                contenido.close();
            }
            final PDPage pagina = new PDPage(PDRectangle.LETTER);
            documento.addPage(pagina);
            contenido = new PDPageContentStream(documento, pagina);
            y = pagina.getMediaBox().getHeight() - MARGEN;
        }

        void texto(final String texto, final PDType1Font fuente, final float tamano, final float salto)
                throws IOException {
            if (y < MARGEN + salto) {
                nuevaPagina();
            }
            if (!texto.isEmpty()) {
                contenido.beginText();
                contenido.setFont(fuente, tamano);
                contenido.newLineAtOffset(MARGEN, y);
                contenido.showText(sanear(texto));
                contenido.endText();
            }
            y -= salto;
        }

        void fin() throws IOException {
            contenido.close();
            contenido = null;
        }
    }
}
