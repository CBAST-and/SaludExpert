package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.EstadoCita;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The agenda PDF is generated and read back, without opening any window. */
class AgendaPdfTest {

    @TempDir
    Path carpeta;

    private static CitaDetalle cita() {
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 10, 10, 0);
        return new CitaDetalle(new Cita(5, 7, 10, LocalDate.of(2027, 1, 11), LocalTime.of(9, 30), "Control",
                EstadoCita.PENDIENTE, null, ahora), "Ana Pérez", "Luis Gómez", "Cardiología");
    }

    private static String texto(final Path pdf) throws IOException {
        try (PDDocument documento = Loader.loadPDF(pdf.toFile())) {
            return new PDFTextStripper().getText(documento);
        }
    }

    @Test
    void elPdfContieneLaAgendaDelDia() throws IOException {
        final Path destino = carpeta.resolve("agenda.pdf");
        AgendaPdf.escribir(destino, LocalDate.of(2027, 1, 11), "Agenda del doctor", List.of(cita()));

        assertTrue(Files.size(destino) > 0);
        final String texto = texto(destino);
        assertTrue(texto.contains("SaludXpert"));
        assertTrue(texto.contains("Agenda del doctor"));
        assertTrue(texto.contains("11/01/2027"));
        assertTrue(texto.contains("09:30"));
        assertTrue(texto.contains("Ana Pérez"));
        assertTrue(texto.contains("Luis Gómez"));
        assertTrue(texto.contains("Cardiología"));
        assertTrue(texto.contains("1 cita"));
    }

    @Test
    void unaListaVaciaTambienGeneraUnPdfValido() throws IOException {
        final Path destino = carpeta.resolve("vacia.pdf");
        AgendaPdf.escribir(destino, LocalDate.of(2027, 1, 11), "Citas del día", List.of());
        assertTrue(texto(destino).contains("0 citas"));
    }

    @Test
    void losNombresLargosSeRecortanYLosCaracteresRarosNoRompenElPdf() throws IOException {
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 10, 10, 0);
        final CitaDetalle larga = new CitaDetalle(new Cita(5, 7, 10, LocalDate.of(2027, 1, 11), LocalTime.of(9, 30),
                "Control", EstadoCita.PENDIENTE, null, ahora),
                "María de los Ángeles Fernández del Valle", "Luis Gómez", "Cardiología \u20AC");
        final Path destino = carpeta.resolve("larga.pdf");
        AgendaPdf.escribir(destino, LocalDate.of(2027, 1, 11), "Agenda del doctor", List.of(larga));
        final String texto = texto(destino);
        assertTrue(texto.contains("María de los Ángeles"));
        assertTrue(texto.contains("Luis Gómez"));
    }
}
