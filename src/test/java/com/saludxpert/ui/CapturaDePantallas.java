package com.saludxpert.ui;

import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.NuevaEspecialidad;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CuentaCreada;
import com.saludxpert.ui.vistas.PanelMarca;
import com.saludxpert.ui.vistas.Seccion;
import com.saludxpert.ui.vistas.VistaAuditoria;
import com.saludxpert.ui.vistas.VistaCambioPassword;
import com.saludxpert.ui.vistas.VistaCarga;
import com.saludxpert.ui.vistas.VistaConfiguracionCentro;
import com.saludxpert.ui.vistas.VistaError;
import com.saludxpert.ui.vistas.VistaEspecialidades;
import com.saludxpert.ui.vistas.VistaLogin;
import com.saludxpert.ui.vistas.VistaPanelPrincipal;
import com.saludxpert.ui.vistas.VistaPersonalAdmin;
import com.saludxpert.ui.vistas.VistaPrimerArranque;
import com.saludxpert.ui.vistas.VistaRegistro;
import com.saludxpert.ui.vm.AuditoriaViewModel;
import com.saludxpert.ui.vm.CambioPasswordViewModel;
import com.saludxpert.ui.vm.ConfiguracionCentroViewModel;
import com.saludxpert.ui.vm.EspecialidadesViewModel;
import com.saludxpert.ui.vm.LoginViewModel;
import com.saludxpert.ui.vm.PersonalAdminViewModel;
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
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.util.Duration;
import javax.imageio.ImageIO;

/**
 * Herramienta de desarrollo (no es una prueba): dibuja cada pantalla en un PNG para revisar el aspecto sin abrir la
 * aplicaciÃ³n. Uso: java ... com.saludxpert.ui.CapturaDePantallas carpeta-de-salida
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
            v.fijar(0.65, "Actualizando la base de datosâ€¦");
            return v;
        }));
        pendientes.add(new Captura("2-error", VistaCarga.ANCHO, VistaCarga.ALTO, () -> new VistaError(
                "No se pudo conectar a la base de datos (jdbc:mysql://localhost:3306/saludxpert). Revisa la "
                        + "configuraciÃ³n y que el servidor estÃ© en marcha.", () -> { }, () -> { })));
        pendientes.add(new Captura("3-primer-arranque", ancho, alto, () -> {
            final VistaPrimerArranque v = new VistaPrimerArranque(
                    new PrimerArranqueViewModel((c, p) -> null), () -> { }, () -> { });
            v.mostrarError("Las contraseÃ±as no coinciden.");
            return v;
        }));
        pendientes.add(new Captura("4-login", ancho, alto, () -> new VistaLogin(
                new LoginViewModel((c, p) -> null), s -> { }, () -> { }, null, "Administrador creado. Ahora inicia sesiÃ³n.")));
        pendientes.add(new Captura("5-login-error-con-registro", ancho, alto, () -> {
            final VistaLogin v = new VistaLogin(new LoginViewModel((c, p) -> null), s -> { }, () -> { }, () -> { }, null);
            v.mostrarError("Correo o contraseÃ±a incorrectos.");
            return v;
        }));
        pendientes.add(new Captura("6-cambio-password", ancho, alto, () -> new VistaCambioPassword(
                new CambioPasswordViewModel(sesion(Rol.DOCTOR, true), (s, a, n) -> s), s -> { }, () -> { })));
        pendientes.add(new Captura("7-panel-principal", 1350, 785, () -> new VistaPanelPrincipal(
                sesion(Rol.PACIENTE, false), "Centro mÃ©dico", List.of(), () -> { })));
        pendientes.add(new Captura("8-registro", ancho, alto, () -> {
            final VistaRegistro v = new VistaRegistro(new RegistroViewModel((c, p, d) -> null), () -> { }, () -> { },
                    () -> { });
            v.mostrarError("Las contraseÃ±as no coinciden.");
            return v;
        }));
        pendientes.add(new Captura("9-configuracion-centro", ancho, alto, () -> {
            final List<TramoHorario> horario = List.of(
                    new TramoHorario(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(17, 0)),
                    new TramoHorario(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(17, 0)),
                    new TramoHorario(DayOfWeek.SATURDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));
            final VistaConfiguracionCentro v = new VistaConfiguracionCentro(new ConfiguracionCentroViewModel(
                    new ConfiguracionCentro("Centro mÃ©dico", 30, 60, 90, 2, 3, ZoneId.of("America/Santo_Domingo")),
                    horario, (c, h) -> { }), () -> { }, () -> { });
            v.mostrarError("La duraciÃ³n de la franja (minutos) debe estar entre 5 y 240.");
            return v;
        }));
        pendientes.add(new Captura("10-panel-admin", 1350, 785, () -> new VistaPanelPrincipal(
                sesion(Rol.ADMIN, false), "Centro mÃ©dico",
                List.of(
                        new Seccion("Centro y horario", () -> new Label("Contenido de Centro y horario")),
                        new Seccion("DÃ­as cerrados", () -> new Label("Contenido de DÃ­as cerrados")),
                        new Seccion("Horario por doctor", () -> new Label("Contenido de Horario por doctor")),
                        new Seccion("Personal", () -> new VistaPersonalAdmin(personal())),
                        new Seccion("AuditorÃ­a", () -> new Label("Contenido de AuditorÃ­a")),
                        new Seccion("Reportes", () -> new Label("Contenido de Reportes")),
                        new Seccion("Especialidades", () -> new Label("Contenido de Especialidades"))),
                () -> { })));
        pendientes.add(new Captura("11-personal", 1350, 785, () -> new VistaPersonalAdmin(personal())));
        pendientes.add(new Captura("12-auditoria", 1350, 785, () -> new VistaAuditoria(
                new AuditoriaViewModel(sesion(Rol.ADMIN, false), (s, limite) -> auditar()))));
        pendientes.add(new Captura("13-especialidades", 1350, 785, () -> new VistaEspecialidades(especialidades())));
        siguiente();
    }

    private static PersonalAdminViewModel personal() {
        return new PersonalAdminViewModel(sesion(Rol.ADMIN, false),
                new PersonalAdminViewModel.Personal() {
                    @Override
                    public List<PersonalAdminViewModel.Fila> listar(final Sesion s) {
                        return List.of(
                                new PersonalAdminViewModel.Fila("Doctor", 1, "Dr. SebastiÃ¡n Pilier",
                                        "sebas.pilier@saludxpert.com", true),
                                new PersonalAdminViewModel.Fila("Doctor", 2, "Dra. Elena Mendoza",
                                        "elena.mendoza@saludxpert.com", true),
                                new PersonalAdminViewModel.Fila("Recepcionista", 3, "Carlos Santana",
                                        "carlos.santana@saludxpert.com", false));
                    }

                    @Override
                    public int desactivar(final Sesion s, final long usuarioId) {
                        return 0;
                    }

                    @Override
                    public void reactivar(final Sesion s, final long usuarioId) {
                    }

                    @Override
                    public String restablecerPassword(final Sesion s, final long usuarioId) {
                        return "";
                    }
                },
                new PersonalAdminViewModel.Altas() {
                    @Override
                    public CuentaCreada<Doctor> crearDoctor(final Sesion s, final String correo,
                            final NuevoDoctor datos) {
                        return null;
                    }

                    @Override
                    public CuentaCreada<Recepcionista> crearRecepcionista(final Sesion s, final String correo,
                            final NuevaRecepcionista datos) {
                        return null;
                    }

                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        return List.of(new Especialidad(1, "Medicina general", null),
                                new Especialidad(2, "Pediatría", null));
                    }
                });
    }

    private static List<RegistroAuditoria> auditar() {
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 10, 10, 0);
        return List.of(
                new RegistroAuditoria(6, 1L, "sebas.pilier@saludxpert.com", AccionAuditoria.INICIO_SESION,
                        "usuarios", 1L, null, ahora),
                new RegistroAuditoria(5, 1L, "sebas.pilier@saludxpert.com", AccionAuditoria.AGENDAR_CITA,
                        "citas", 12L, "paciente 7, doctor 10", ahora.minusMinutes(5)),
                new RegistroAuditoria(4, null, null, AccionAuditoria.INICIO_SESION_FALLIDO, "usuarios", null,
                        "correo desconocido", ahora.minusMinutes(9)),
                new RegistroAuditoria(3, 1L, "sebas.pilier@saludxpert.com", AccionAuditoria.CAMBIO_PASSWORD,
                        "usuarios", 1L, null, ahora.minusMinutes(12)),
                new RegistroAuditoria(2, 1L, "sebas.pilier@saludxpert.com", AccionAuditoria.CREAR_PRIMER_ADMIN,
                        "usuarios", 1L, null, ahora.minusMinutes(20)),
                new RegistroAuditoria(1, 1L, "sebas.pilier@saludxpert.com", AccionAuditoria.CANCELAR_CITA,
                        "citas", 4L, "por el personal", ahora.minusMinutes(30)));
    }

    private static EspecialidadesViewModel especialidades() {
        return new EspecialidadesViewModel(sesion(Rol.ADMIN, false),
                new EspecialidadesViewModel.Especialidades() {
                    @Override
                    public List<Especialidad> listar(final Sesion s) {
                        return List.of(new Especialidad(1, "Medicina general", null),
                                new Especialidad(2, "PediatrÃ­a", "AtenciÃ³n de niÃ±os y adolescentes"),
                                new Especialidad(3, "CardiologÃ­a", null));
                    }

                    @Override
                    public Especialidad crear(final Sesion s, final NuevaEspecialidad datos) {
                        return null;
                    }

                    @Override
                    public Especialidad editar(final Sesion s, final long id, final NuevaEspecialidad datos) {
                        return null;
                    }

                    @Override
                    public void eliminar(final Sesion s, final long id) {
                    }
                });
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
