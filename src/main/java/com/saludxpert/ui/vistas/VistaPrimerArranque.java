package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Usuario;
import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.PrimerArranqueViewModel;
import com.saludxpert.ui.vm.Resultado;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** First-run wizard step 1: creates the administrator account. */
public final class VistaPrimerArranque extends FormularioDeEntrada {

    private final PrimerArranqueViewModel vm;
    private final Runnable alTerminar;
    private final Button crear = Componentes.botonPrimario("Crear administrador");
    private final TextField correo = new TextField();
    private final Componentes.ContrasenaCampo password = Componentes.campoContrasena("Contraseña");
    private final Componentes.ContrasenaCampo confirmacion = Componentes.campoContrasena("Repite la contraseña");

    /**
     * @param vm         view model bound to the fields
     * @param alTerminar called once the administrator exists (the caller moves to step 2)
     * @param alSalir    what to run when the window is closed
     */
    public VistaPrimerArranque(final PrimerArranqueViewModel vm, final Runnable alTerminar, final Runnable alSalir) {
        super(new PanelMarca("¡Bienvenido!", "Vamos a dejar el sistema listo en un minuto."), alSalir);
        this.vm = vm;
        this.alTerminar = alTerminar;

        correo.setPromptText("Correo del administrador");
        correo.textProperty().bindBidirectional(vm.correo());
        password.campo().textProperty().bindBidirectional(vm.password());
        confirmacion.campo().textProperty().bindBidirectional(vm.confirmacion());

        final Label titulo = etiqueta("Primer arranque", "sx-titulo-formulario");
        final Label subtitulo = etiqueta("Paso 1 de 2. Crea la cuenta del administrador. Con ella configurarás el centro "
                + "médico y darás de alta al personal.", "sx-subtitulo");
        final Label requisitos = etiqueta("Contraseña: " + PrimerArranqueViewModel.REQUISITOS_PASSWORD, "sx-ayuda");

        crear.setOnAction(e -> intentar());

        formulario.getChildren().addAll(
                Componentes.espacio(40), titulo, subtitulo, Componentes.espacio(18),
                Componentes.campo("email.png", correo), Componentes.espacio(2), password, confirmacion,
                requisitos, error, Componentes.espacio(10), crear);
    }

    /** Runs the creation off the UI thread, disabling the button meanwhile. */
    private void intentar() {
        mostrarError("");
        crear.setDisable(true);
        crear.setText("Creando…");
        Tareas.enSegundoPlano(vm::crear, this::terminar, causa -> {
            reactivar();
            mostrarError("Ocurrió un error inesperado. Intenta de nuevo.");
        });
    }

    private void terminar(final Resultado<Usuario> resultado) {
        if (resultado instanceof Resultado.Exito<Usuario>) {
            alTerminar.run();
        } else if (resultado instanceof Resultado.Fallo<Usuario> fallo) {
            reactivar();
            mostrarError(fallo.mensaje());
        }
    }

    private void reactivar() {
        crear.setDisable(false);
        crear.setText("Crear administrador");
    }
}
