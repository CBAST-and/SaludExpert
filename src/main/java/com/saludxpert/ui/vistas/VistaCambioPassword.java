package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.seguridad.Sesion;
import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.CambioPasswordViewModel;
import com.saludxpert.ui.vm.PrimerArranqueViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.util.function.Consumer;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Password-change screen, mandatory when logging in with a temporary password. */
public final class VistaCambioPassword extends FormularioDeEntrada {

    private final CambioPasswordViewModel vm;
    private final Consumer<Sesion> alCambiar;
    private final Button cambiar = Componentes.botonPrimario("Cambiar contraseña");
    private final Componentes.ContrasenaCampo actual = Componentes.campoContrasena("Contraseña actual (la temporal)");
    private final Componentes.ContrasenaCampo nueva = Componentes.campoContrasena("Contraseña nueva");
    private final Componentes.ContrasenaCampo confirmacion = Componentes.campoContrasena("Repite la contraseña nueva");

    /**
     * @param vm       view model bound to the fields
     * @param alCambiar called with the updated session when the change succeeds
     * @param alSalir  what to run when the window is closed
     */
    public VistaCambioPassword(final CambioPasswordViewModel vm, final Consumer<Sesion> alCambiar,
            final Runnable alSalir) {
        super(new PanelMarca("Un último paso", "Elige una contraseña que solo tú conozcas."), alSalir);
        this.vm = vm;
        this.alCambiar = alCambiar;

        actual.campo().textProperty().bindBidirectional(vm.actual());
        nueva.campo().textProperty().bindBidirectional(vm.nueva());
        confirmacion.campo().textProperty().bindBidirectional(vm.confirmacion());

        final Label titulo = etiqueta("Cambia tu contraseña", "sx-titulo-formulario");
        titulo.setWrapText(true);
        final Label subtitulo = etiqueta("Entraste con una contraseña temporal. Para continuar debes cambiarla.",
                "sx-subtitulo");
        final Label requisitos = etiqueta("Contraseña nueva: " + PrimerArranqueViewModel.REQUISITOS_PASSWORD, "sx-ayuda");

        cambiar.setOnAction(e -> intentar());

        formulario.getChildren().addAll(
                Componentes.espacio(50), titulo, subtitulo, Componentes.espacio(18),
                actual, nueva, confirmacion, requisitos, error, Componentes.espacio(10), cambiar);
    }

    /** Runs the change off the UI thread, disabling the button meanwhile. */
    private void intentar() {
        mostrarError("");
        cambiar.setDisable(true);
        cambiar.setText("Guardando…");
        Tareas.enSegundoPlano(vm::cambiar, this::terminar, causa -> {
            reactivar();
            mostrarError("Ocurrió un error inesperado. Intenta de nuevo.");
        });
    }

    private void terminar(final Resultado<Sesion> resultado) {
        if (resultado instanceof Resultado.Exito<Sesion> exito) {
            alCambiar.accept(exito.valor());
        } else if (resultado instanceof Resultado.Fallo<Sesion> fallo) {
            reactivar();
            mostrarError(fallo.mensaje());
        }
    }

    private void reactivar() {
        cambiar.setDisable(false);
        cambiar.setText("Cambiar contraseña");
    }
}
