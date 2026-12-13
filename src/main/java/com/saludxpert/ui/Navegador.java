package com.saludxpert.ui;

import com.saludxpert.config.ConfigException;
import com.saludxpert.db.DbException;
import com.saludxpert.dominio.ConfiguracionCentro;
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
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decide qué pantalla se muestra y cuándo: carga, error, primer arranque (administrador y configuración del centro),
 * inicio de sesión, registro, cambio de contraseña y panel principal. Cada pantalla vive en su propia ventana; al
 * pasar a la siguiente se cierra la anterior.
 */
public final class Navegador {

    private static final Logger LOG = LoggerFactory.getLogger(Navegador.class);
    private static final double ANCHO_PRINCIPAL = 1350;
    private static final double ALTO_PRINCIPAL = 785;

    /** Lo que el paso 2 del asistente necesita: la sesión del administrador recién creado y lo que hay configurado. */
    private record PreparacionCentro(Sesion sesion, ConfiguracionCentro configuracion, List<TramoHorario> horario) {
    }

    private Servicios servicios;
    private Stage actual;

    /** Arranca la aplicación: muestra la pantalla de carga y empieza a prepararlo todo. */
    public void iniciar() {
        cerrarServicios();
        final VistaCarga vista = new VistaCarga();
        mostrar(ventanaSinBordes(vista, VistaCarga.ANCHO, VistaCarga.ALTO));

        final Task<Arranque.Estado> tarea = new Task<>() {
            @Override
            protected Arranque.Estado call() {
                return Arranque.ejecutar((fraccion, mensaje) -> {
                    updateProgress(fraccion, 1.0);
                    updateMessage(mensaje);
                });
            }
        };
        vista.enlazar(tarea.progressProperty(), tarea.messageProperty());
        tarea.setOnSucceeded(e -> {
            final Arranque.Estado estado = tarea.getValue();
            final PauseTransition pausa = new PauseTransition(Duration.millis(450));
            pausa.setOnFinished(f -> arrancado(estado));
            pausa.play();
        });
        tarea.setOnFailed(e -> {
            LOG.error("No se pudo iniciar la aplicación", tarea.getException());
            mostrarError(mensajeDeError(tarea.getException()));
        });
        final Thread hilo = new Thread(tarea, "saludxpert-arranque");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void arrancado(final Arranque.Estado estado) {
        servicios = estado.servicios();
        if (estado.necesitaConfiguracionInicial()) {
            mostrarPrimerArranque();
        } else {
            mostrarLogin(null);
        }
    }

    // ---------------------------------------------------------------------------- pantallas

    private void mostrarError(final String mensaje) {
        mostrar(ventanaSinBordes(new VistaError(mensaje, this::iniciar, this::salir), VistaCarga.ANCHO, VistaCarga.ALTO));
    }

    private void mostrarPrimerArranque() {
        final PrimerArranqueViewModel vm = new PrimerArranqueViewModel(servicios.primerArranque::crearPrimerAdministrador);
        final VistaPrimerArranque vista = new VistaPrimerArranque(vm,
                () -> prepararConfiguracionDelCentro(vm.correo().get().trim(), vm.password().get()), this::salir);
        mostrar(ventanaSinBordes(vista, PanelMarca.ANCHO * 2, PanelMarca.ALTO));
    }

    /**
     * Paso 2 del asistente: con las credenciales del administrador recién creado inicia su sesión (sin hacerle escribir
     * todo otra vez) y lee la configuración actual del centro. Si algo falla, el administrador ya existe: se vuelve al
     * inicio de sesión como antes.
     */
    private void prepararConfiguracionDelCentro(final String correo, final String password) {
        Tareas.enSegundoPlano(() -> {
            final Sesion sesion = servicios.autenticacion.iniciarSesion(correo, password);
            return new PreparacionCentro(sesion, servicios.horarios.configuracion(sesion),
                    servicios.horarios.horarioCentro(sesion));
        }, this::mostrarConfiguracionDelCentro, causa -> {
            LOG.warn("No se pudo preparar la configuración del centro", causa);
            mostrarLogin("Administrador creado. Ahora inicia sesión.");
        });
    }

    private void mostrarConfiguracionDelCentro(final PreparacionCentro preparacion) {
        final Sesion sesion = preparacion.sesion();
        final ConfiguracionCentroViewModel vm = new ConfiguracionCentroViewModel(preparacion.configuracion(),
                preparacion.horario(), (configuracion, horario) -> {
                    servicios.horarios.establecerHorarioCentro(sesion, horario);
                    servicios.horarios.actualizarConfiguracion(sesion, configuracion);
                });
        final VistaConfiguracionCentro vista = new VistaConfiguracionCentro(vm,
                () -> sesionIniciada(sesion), this::salir);
        mostrar(ventanaSinBordes(vista, PanelMarca.ANCHO * 2, PanelMarca.ALTO));
    }

    private void mostrarLogin(final String aviso) {
        final LoginViewModel vm = new LoginViewModel(servicios.autenticacion::iniciarSesion);
        final VistaLogin vista = new VistaLogin(vm, this::sesionIniciada, this::salir, this::mostrarRegistro, aviso);
        mostrar(ventanaSinBordes(vista, PanelMarca.ANCHO * 2, PanelMarca.ALTO));
    }

    private void mostrarRegistro() {
        final RegistroViewModel vm = new RegistroViewModel(servicios.registro::registrarPaciente);
        final VistaRegistro vista = new VistaRegistro(vm,
                () -> mostrarLogin("Cuenta creada. Ahora inicia sesión."), () -> mostrarLogin(null), this::salir);
        mostrar(ventanaSinBordes(vista, PanelMarca.ANCHO * 2, PanelMarca.ALTO));
    }

    private void sesionIniciada(final Sesion sesion) {
        servicios.sesion.iniciar(sesion);
        if (sesion.debeCambiarPassword()) {
            mostrarCambioPassword(sesion);
        } else {
            mostrarPanelPrincipal(sesion);
        }
    }

    private void mostrarCambioPassword(final Sesion sesion) {
        final CambioPasswordViewModel vm = new CambioPasswordViewModel(sesion, servicios.autenticacion::cambiarPassword);
        final VistaCambioPassword vista = new VistaCambioPassword(vm, nueva -> {
            servicios.sesion.iniciar(nueva);
            mostrarPanelPrincipal(nueva);
        }, this::cerrarSesion);
        mostrar(ventanaSinBordes(vista, PanelMarca.ANCHO * 2, PanelMarca.ALTO));
    }

    private void mostrarPanelPrincipal(final Sesion sesion) {
        String centro = "SaludXpert";
        try {
            centro = servicios.horarios.configuracion(sesion).nombre();
        } catch (RuntimeException e) {
            LOG.warn("No se pudo leer el nombre del centro", e);
        }
        final VistaPanelPrincipal vista = new VistaPanelPrincipal(sesion, centro, this::cerrarSesion);
        final Rectangle2D pantalla = Screen.getPrimary().getVisualBounds();
        final double ancho = Math.min(ANCHO_PRINCIPAL, pantalla.getWidth());
        final double alto = Math.min(ALTO_PRINCIPAL, pantalla.getHeight());
        final Stage ventana = ventana(vista, ancho, alto, StageStyle.DECORATED);
        ventana.setTitle("SaludXpert");
        ventana.setMinWidth(Math.min(1000, ancho));
        ventana.setMinHeight(Math.min(650, alto));
        ventana.setOnCloseRequest(e -> {
            e.consume();
            salir();
        });
        mostrar(ventana);
    }

    private void cerrarSesion() {
        servicios.sesion.cerrar();
        mostrarLogin(null);
    }

    /** Cierra la aplicación liberando la base de datos. */
    public void salir() {
        cerrarServicios();
        Platform.exit();
    }

    /** Libera los recursos (se llama también al cerrar la aplicación). */
    public void cerrarServicios() {
        if (servicios != null) {
            servicios.close();
            servicios = null;
        }
    }

    // ---------------------------------------------------------------------------- ventanas

    private static Stage ventanaSinBordes(final Parent raiz, final double ancho, final double alto) {
        return ventana(raiz, ancho, alto, StageStyle.UNDECORATED);
    }

    private static Stage ventana(final Parent raiz, final double ancho, final double alto, final StageStyle estilo) {
        final Scene escena = new Scene(raiz, ancho, alto);
        escena.getStylesheets().addAll(Recursos.hojasDeEstilo());
        final Stage ventana = new Stage(estilo);
        ventana.setScene(escena);
        ventana.setResizable(estilo == StageStyle.DECORATED);
        ventana.getIcons().add(Recursos.imagen("sxp_logo.png"));
        ventana.setTitle("SaludXpert");
        ventana.centerOnScreen();
        return ventana;
    }

    /** Muestra la nueva ventana y cierra la anterior (en ese orden, para que nunca quede la aplicación sin ventanas). */
    private void mostrar(final Stage nueva) {
        final Stage anterior = actual;
        actual = nueva;
        nueva.show();
        nueva.centerOnScreen();
        if (anterior != null) {
            anterior.close();
        }
    }

    private static String mensajeDeError(final Throwable causa) {
        if (causa instanceof ConfigException || causa instanceof DbException) {
            return causa.getMessage();
        }
        return "Ocurrió un error inesperado al iniciar: " + causa.getClass().getSimpleName() + ".";
    }
}
