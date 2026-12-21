package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.FichaPaciente;
import com.saludxpert.ui.vm.BuscarPacienteViewModel;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Reception's "find a patient" section: search and show the basic record. */
public final class VistaBuscarPaciente extends VBox {

    private final BuscarPacienteViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final TextField texto = new TextField();
    private final Button buscar = Componentes.botonPrimario("Buscar");
    private final TableView<DatosBasicos> tabla = new TableView<>();
    private final Button ver = Componentes.botonSecundario("Ver ficha");
    private final VBox detalle = new VBox(4);

    /**
     * @param vm view model wired to the services
     */
    public VistaBuscarPaciente(final BuscarPacienteViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        texto.textProperty().bindBidirectional(vm.texto());
        texto.setPromptText("Nombre o cédula (mínimo 2 caracteres)");
        buscar.setOnAction(e -> ejecutar(vm::buscar, lista -> { }));
        HBox.setHgrow(texto, Priority.ALWAYS);

        tabla.setItems(vm.resultados());
        tabla.setPlaceholder(etiqueta("Sin resultados.", "sx-ayuda"));
        tabla.getColumns().add(columna("Nombre", p -> p.nombre() + " " + p.apellido()));
        tabla.getColumns().add(columna("Cédula", p -> p.cedula().formateada()));
        tabla.getColumns().add(columna("Teléfono", p -> p.telefono().formateado()));
        tabla.getColumns().add(columna("Nacimiento", p -> String.valueOf(p.fechaNacimiento())));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        ver.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        ver.setOnAction(e -> {
            final DatosBasicos seleccionado = tabla.getSelectionModel().getSelectedItem();
            if (seleccionado != null) {
                ejecutar(() -> vm.ver(seleccionado), this::mostrarFicha);
            }
        });

        final HBox barra = new HBox(12, texto, buscar, ver);
        barra.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(
                etiqueta("Buscar paciente", "sx-titulo-formulario"),
                etiqueta("Solo se muestran datos básicos de contacto.", "sx-subtitulo"),
                barra,
                tabla,
                detalle,
                error);
    }

    private static TableColumn<DatosBasicos, String> columna(final String titulo,
            final Function<DatosBasicos, String> valor) {
        final TableColumn<DatosBasicos, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        return columna;
    }

    private void mostrarFicha(final FichaPaciente ficha) {
        detalle.getChildren().setAll(
                etiqueta("Ficha de " + ficha.basicos().nombre() + " " + ficha.basicos().apellido(),
                        "sx-titulo-formulario"),
                etiqueta("Cédula: " + ficha.basicos().cedula().formateada(), "sx-subtitulo"),
                etiqueta("Teléfono: " + ficha.basicos().telefono().formateado(), "sx-subtitulo"),
                etiqueta("Seguro: " + (ficha.basicos().nombreSeguro() == null ? "-" : ficha.basicos().nombreSeguro()),
                        "sx-subtitulo"),
                etiqueta("Dirección: " + (ficha.basicos().direccion() == null ? "-" : ficha.basicos().direccion()),
                        "sx-subtitulo"));
    }

    private <T> void ejecutar(final java.util.function.Supplier<com.saludxpert.ui.vm.Resultado<T>> accion,
            final java.util.function.Consumer<T> alExito) {
        error.setText("");
        Acciones.ejecutar(accion, alExito, error::setText);
    }
}
