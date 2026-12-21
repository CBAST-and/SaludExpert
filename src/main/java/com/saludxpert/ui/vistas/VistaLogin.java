package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.seguridad.Sesion;
import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.LoginViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

/** Login screen (same design as v1: gradient on the left, white form on the right). */
public final class VistaLogin extends FormularioDeEntrada {

    private final LoginViewModel vm;
    private final Consumer<Sesion> alIniciar;
    private final Button entrar = Componentes.botonPrimario("Iniciar sesión");
    private final TextField correo = new TextField();
    private final Componentes.ContrasenaCampo password = Componentes.campoContrasena("Contraseña");

    /**
     * @param vm          view model bound to the fields
     * @param alIniciar   called with the session when login succeeds
     * @param alSalir     what to run when the window is closed
     * @param alRegistrarse what to run when "Regístrate" is pressed; if null, the link is not shown
     * @param aviso       initial informational message (for example "Administrador creado"); may be null
     */
    public VistaLogin(final LoginViewModel vm, final Consumer<Sesion> alIniciar, final Runnable alSalir,
            final Runnable alRegistrarse, final String aviso) {
        super(new PanelMarca("¡La salud no espera!", "Ingresa ahora para brindar una atención eficiente."), alSalir);
        this.vm = vm;
        this.alIniciar = alIniciar;

        correo.setPromptText("Correo electrónico");
        correo.textProperty().bindBidirectional(vm.correo());
        password.campo().textProperty().bindBidirectional(vm.password());

        final Label titulo = etiqueta("Inicia sesión", "sx-titulo-formulario");
        final Label subtitulo = etiqueta("Ingresa con tu correo y tu contraseña.", "sx-subtitulo");
        this.aviso.setText(aviso == null ? "" : aviso);

        entrar.setOnAction(e -> intentar());

        formulario.getChildren().addAll(
                Componentes.espacio(70), titulo, subtitulo, Componentes.espacio(26),
                Componentes.campo("email.png", correo), Componentes.espacio(4), password,
                Componentes.espacio(2), this.aviso, error, Componentes.espacio(10), entrar);

        if (alRegistrarse != null) {
            final Label pregunta = etiqueta("¿Aún no tienes una cuenta?", "sx-ayuda");
            final Button enlace = Componentes.enlace("Regístrate");
            enlace.setOnAction(e -> alRegistrarse.run());
            final HBox fila = new HBox(6, pregunta, enlace);
            fila.setAlignment(Pos.CENTER);
            formulario.getChildren().addAll(Componentes.espacio(6), fila);
        }
    }

    /** Runs the login off the UI thread, disabling the button meanwhile. */
    private void intentar() {
        mostrarError("");
        entrar.setDisable(true);
        entrar.setText("Ingresando…");
        Tareas.enSegundoPlano(vm::iniciar, this::terminar, causa -> {
            reactivar();
            mostrarError("Ocurrió un error inesperado. Intenta de nuevo.");
        });
    }

    private void terminar(final Resultado<Sesion> resultado) {
        if (resultado instanceof Resultado.Exito<Sesion> exito) {
            alIniciar.accept(exito.valor());
        } else if (resultado instanceof Resultado.Fallo<Sesion> fallo) {
            reactivar();
            vm.password().set("");
            mostrarError(fallo.mensaje());
            password.campo().requestFocus();
        }
    }

    private void reactivar() {
        entrar.setDisable(false);
        entrar.setText("Iniciar sesión");
    }
}
