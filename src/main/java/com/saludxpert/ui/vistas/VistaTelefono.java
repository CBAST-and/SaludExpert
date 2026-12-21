package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.ui.vm.TelefonoViewModel;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Staff "my phone" section: shows the current phone and lets it be changed. */
public final class VistaTelefono extends VBox {

    private final TelefonoViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final Label actual = etiqueta("", "sx-subtitulo");
    private final TextField nuevo = new TextField();
    private final Button guardar = Componentes.botonPrimario("Guardar teléfono");

    /**
     * @param vm view model wired to the services
     */
    public VistaTelefono(final TelefonoViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));
        setMaxWidth(520);

        actual.textProperty().bind(vm.actual().concat("  (actual)"));
        nuevo.textProperty().bindBidirectional(vm.nuevo());
        nuevo.setPromptText("Teléfono (10 dígitos)");
        guardar.setOnAction(e -> guardar());

        getChildren().addAll(
                etiqueta("Mi teléfono", "sx-titulo-formulario"),
                actual,
                Componentes.campoSinIcono(nuevo),
                error, aviso,
                guardar);

        Acciones.ejecutar(vm::cargar, telefono -> { }, error::setText);
    }

    private void guardar() {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(vm::guardar, aviso::setText, error::setText);
    }
}
