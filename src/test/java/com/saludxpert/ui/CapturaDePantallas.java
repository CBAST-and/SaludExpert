package com.saludxpert.ui;

import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.ui.vistas.PanelMarca;
import com.saludxpert.ui.vistas.VistaCambioPassword;
import com.saludxpert.ui.vistas.VistaCarga;
import com.saludxpert.ui.vistas.VistaConfiguracionCentro;
import com.saludxpert.ui.vistas.VistaError;
import com.saludxpert.ui.vistas.VistaLogin;
import com.saludxpert.ui.vistas.VistaPanelPrincipal;
import com.saludxpert.ui.vistas.VistaPrimerArranque;
import com.saludxpert.ui.vistas.VistaRegistro;
import com.saludxpert.ui.vm.CambioPasswordViewModel;
import com.saludxpert.ui.vm.ConfiguracionCentroViewModel;
import com.saludxpert.ui.vm.LoginViewModel;
import com.saludxpert.ui.vm.PrimerArranqueViewModel;
import com.saludxpert.ui.vm.RegistroViewModel;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.util.Duration;
import javax.imageio.ImageIO;

/**
 * Herramienta de desarrollo (no es una prueba): dibuja cada pantalla en un PNG para revisar el aspecto sin abrir la
 * aplicación. Uso: java ... com.saludxpert.ui.CapturaDePantallas carpeta-de-salida
 */
public final class CapturaDePantallas extends Application {

    private record Captura(String nombre, double ancho, double alto, Supplier<Parent> vista) {
    }

    private final Deque<Captura> pendientes = new ArrayDeque<>();
    private File carpeta;

    public static void main(final String[] args) {
        launch(args);
    }

    private static Sesion sesion(final Rol rol, final boolean temporal) {
        return new Sesion(1, Correo.de("ana@correo.com"), rol, 7L, temporal, LocalDateTime.of(2027, 1, 10, 10, 0));
    }

    @Override
    public void start(final Stage ignorada) {
        carpeta = new File(getParameters().getRaw().get(0));
        carpeta.mkdirs();
        final double ancho = PanelMarca.ANCHO * 2;
        final double alto = PanelMarca.ALTO;

        pendientes.add(new Captura("1-carga", VistaCarga.ANCHO, VistaCarga.ALTO, () -> {
            final VistaCarga v = new VistaCarga();
            v.fijar(0.65, "Actualizando la base de datos…");
            return v;
        }));
        pendientes.add(new Captura("2-error", VistaCarga.ANCHO, VistaCarga.ALTO, () -> new VistaError(
                "No se pudo conectar a la base de datos (jdbc:mysql://localhost:3306/saludxpert). Revisa la "
                        + "configuración y que el servidor esté en marcha.", () -> { }, () -> { })));
        pendientes.add(new Captura("3-primer-arranque", ancho, alto, () -> {
            final VistaPrimerArranque v = new VistaPrimerArranque(
                    new PrimerArranqueViewModel((c, p) -> null), () -> { }, () -> { });
            v.mostrarError("Las contraseñas no coinciden.");
            return v;
        }));
        pendientes.add(new Captura("4-login", ancho, alto, () -> new VistaLogin(
                new LoginViewModel((c, p) -> null), s -> { }, () -> { }, null, "Administrador creado. Ahora inicia sesión.")));
        pendientes.add(new Captura("5-login-error-con-registro", ancho, alto, () -> {
            final VistaLogin v = new VistaLogin(new LoginViewModel((c, p) -> null), s -> { }, () -> { }, () -> { }, null);
            v.mostrarError("Correo o contraseña incorrectos.");
            return v;
        }));
        pendientes.add(new Captura("6-cambio-password", ancho, alto, () -> new VistaCambioPassword(
                new CambioPasswordViewModel(sesion(Rol.DOCTOR, true), (s, a, n) -> s), s -> { }, () -> { })));
        pendientes.add(new Captura("7-panel-principal", 1350, 785, () -> new VistaPanelPrincipal(
                sesion(Rol.PACIENTE, false), "Centro médico", List.of(), () -> { })));
        pendientes.add(new Captura("8-registro", ancho, alto, () -> {
            final VistaRegistro v = new VistaRegistro(new RegistroViewModel((c, p, d) -> null), () -> { }, () -> { },
                    () -> { });
            v.mostrarError("Las contraseñas no coinciden.");
            return v;
        }));
        pendientes.add(new Captura("9-configuracion-centro", ancho, alto, () -> {
            final List<TramoHorario> horario = List.of(
                    new TramoHorario(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(17, 0)),
                    new TramoHorario(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(17, 0)),
                    new TramoHorario(DayOfWeek.SATURDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));
            final VistaConfiguracionCentro v = new VistaConfiguracionCentro(new ConfiguracionCentroViewModel(
                    new ConfiguracionCentro("Centro médico", 30, 60, 90, 2, 3, ZoneId.of("America/Santo_Domingo")),
                    horario, (c, h) -> { }), () -> { }, () -> { });
            v.mostrarError("La duración de la franja (minutos) debe estar entre 5 y 240.");
            return v;
        }));
        siguiente();
    }

    private void siguiente() {
        final Captura c = pendientes.poll();
        if (c == null) {
            Platform.exit();
            return;
        }
        final Scene escena = new Scene(c.vista().get(), c.ancho(), c.alto());
        escena.getStylesheets().addAll(Recursos.hojasDeEstilo());
        final Stage ventana = new Stage();
        ventana.setScene(escena);
        ventana.show();
        final PauseTransition espera = new PauseTransition(Duration.millis(500));
        espera.setOnFinished(e -> {
            try {
                guardar(escena.snapshot(null), new File(carpeta, c.nombre() + ".png"));
            } catch (IOException ex) {
                throw new IllegalStateException(ex);
            }
            ventana.close();
            siguiente();
        });
        espera.play();
    }

    private static void guardar(final WritableImage imagen, final File archivo) throws IOException {
        final int ancho = (int) imagen.getWidth();
        final int alto = (int) imagen.getHeight();
        final PixelReader lector = imagen.getPixelReader();
        final BufferedImage destino = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < alto; y++) {
            for (int x = 0; x < ancho; x++) {
                destino.setRGB(x, y, lector.getArgb(x, y));
            }
        }
        ImageIO.write(destino, "png", archivo);
    }
}
