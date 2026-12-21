package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.ui.vm.MiPerfilViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * "My profile" section for patients: read-only identity data and an editable
 * form for contact and self-declared health data.
 */
public final class VistaMiPerfil extends VBox {

    private final MiPerfilViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final Label identidad = etiqueta("", "sx-subtitulo");
    private final TextField telefono = new TextField();
    private final TextField estatura = new TextField();
    private final TextField peso = new TextField();
    private final ComboBox<TipoSangre> tipoSangre = new ComboBox<>();
    private final TextField seguro = new TextField();
    private final TextField direccion = new TextField();
    private final TextArea enfermedades = new TextArea();
    private final TextArea antecedentes = new TextArea();
    private final Button guardar = Componentes.botonPrimario("Guardar cambios");

    /**
     * @param vm view model wired to the services
     */
    public VistaMiPerfil(final MiPerfilViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));
        setMaxWidth(620);

        identidad.textProperty().bind(vm.nombreCompleto()
                .concat(" · ").concat(vm.cedula()).concat(" · nació el ").concat(vm.fechaNacimiento()));
        telefono.textProperty().bindBidirectional(vm.telefono());
        telefono.setPromptText("Teléfono (10 dígitos)");
        estatura.textProperty().bindBidirectional(vm.estatura());
        estatura.setPromptText("Estatura en cm (opcional)");
        peso.textProperty().bindBidirectional(vm.peso());
        peso.setPromptText("Peso en libras (opcional)");
        tipoSangre.setItems(javafx.collections.FXCollections.observableArrayList(Arrays.asList(TipoSangre.values())));
        tipoSangre.setConverter(new StringConverter<>() {
            @Override
            public String toString(final TipoSangre valor) {
                return valor == null ? "" : valor.etiqueta();
            }

            @Override
            public TipoSangre fromString(final String texto) {
                return null;
            }
        });
        tipoSangre.setMaxWidth(Double.MAX_VALUE);
        tipoSangre.getStyleClass().add("sx-selector");
        tipoSangre.valueProperty().bindBidirectional(vm.tipoSangre());
        seguro.textProperty().bindBidirectional(vm.seguro());
        seguro.setPromptText("Seguro médico (opcional)");
        direccion.textProperty().bindBidirectional(vm.direccion());
        direccion.setPromptText("Dirección (opcional)");
        enfermedades.textProperty().bindBidirectional(vm.enfermedades());
        enfermedades.setPromptText("Enfermedades (opcional)");
        enfermedades.setPrefRowCount(2);
        enfermedades.setWrapText(true);
        antecedentes.textProperty().bindBidirectional(vm.antecedentes());
        antecedentes.setPromptText("Antecedentes (opcional)");
        antecedentes.setPrefRowCount(2);
        antecedentes.setWrapText(true);

        guardar.setOnAction(e -> ejecutar(vm::guardar, this::guardado));

        getChildren().addAll(
                etiqueta("Mi perfil", "sx-titulo-formulario"),
                identidad,
                etiqueta("Los datos de identidad los gestiona el centro; aquí editas tu contacto y tus datos de salud.",
                        "sx-ayuda"),
                Componentes.espacio(4),
                Componentes.campoSinIcono(telefono),
                Componentes.campoSinIcono(estatura),
                Componentes.campoSinIcono(peso),
                etiqueta("Tipo de sangre", "sx-ayuda"), tipoSangre,
                Componentes.campoSinIcono(seguro),
                Componentes.campoSinIcono(direccion),
                Componentes.campoSinIcono(enfermedades),
                Componentes.campoSinIcono(antecedentes),
                error, aviso,
                guardar);

        ejecutar(vm::cargar, ficha -> { });
    }

    private void guardado(final Paciente paciente) {
        ejecutar(vm::cargar, ficha -> aviso.setText("Datos guardados."));
    }

    private <T> void ejecutar(final Supplier<Resultado<T>> accion, final Consumer<T> alExito) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, alExito, error::setText);
    }
}
