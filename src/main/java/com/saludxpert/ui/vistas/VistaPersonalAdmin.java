package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Rol;
import com.saludxpert.ui.vm.PersonalAdminViewModel;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Administrator's staff section: list doctors and receptionists, manage their
 * accounts (deactivate, reactivate, reset password) and create new staff.
 */
public final class VistaPersonalAdmin extends VBox {

    private final PersonalAdminViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final TableView<PersonalAdminViewModel.Fila> tabla = new TableView<>();
    private final Button desactivar = Componentes.botonSecundario("Desactivar");
    private final Button reactivar = Componentes.botonSecundario("Reactivar");
    private final Button restablecer = Componentes.botonSecundario("Restablecer contraseña");
    private final Label temporal = etiqueta("", "sx-aviso");

    private final ComboBox<Rol> rol = new ComboBox<>();
    private final TextField correo = new TextField();
    private final TextField nombre = new TextField();
    private final TextField apellidos = new TextField();
    private final TextField cedula = new TextField();
    private final TextField telefono = new TextField();
    private final ComboBox<Genero> genero = new ComboBox<>();
    private final DatePicker fechaNacimiento = new DatePicker();
    private final ComboBox<Especialidad> especialidad = new ComboBox<>();
    private final Button crear = Componentes.botonPrimario("Crear cuenta");

    /**
     * @param vm view model wired to the services
     */
    public VistaPersonalAdmin(final PersonalAdminViewModel vm) {
        this.vm = vm;
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.filas());
        tabla.setPlaceholder(etiqueta("Todavía no hay personal registrado.", "sx-ayuda"));
        tabla.getColumns().add(columna("Tipo", PersonalAdminViewModel.Fila::tipo));
        tabla.getColumns().add(columna("Nombre", PersonalAdminViewModel.Fila::nombre));
        tabla.getColumns().add(columna("Correo", PersonalAdminViewModel.Fila::correo));
        tabla.getColumns().add(columna("Activa", f -> f.activo() ? "Sí" : "No"));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setPrefHeight(220);
        tabla.getSelectionModel().selectedItemProperty().addListener(
                (obs, antes, ahora) -> vm.seleccionada().set(ahora));

        desactivar.setOnAction(e -> ejecutar(vm::desactivar));
        reactivar.setOnAction(e -> ejecutar(vm::reactivar));
        restablecer.setOnAction(e -> ejecutar(vm::restablecerPassword));
        desactivar.disableProperty().bind(vm.seleccionada().isNull());
        reactivar.disableProperty().bind(vm.seleccionada().isNull());
        restablecer.disableProperty().bind(vm.seleccionada().isNull());
        temporal.textProperty().bind(vm.passwordTemporal());

        final HBox acciones = new HBox(10, desactivar, reactivar, restablecer);
        acciones.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(
                etiqueta("Personal", "sx-titulo-formulario"),
                etiqueta("Gestiona las cuentas y da de alta a doctores y recepcionistas.", "sx-subtitulo"),
                tabla,
                acciones,
                temporal,
                Componentes.espacio(8),
                etiqueta("Nueva cuenta", "sx-titulo-formulario"),
                formularioDeAlta(),
                error, aviso);

        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
        Acciones.ejecutar(vm::cargarEspecialidades, lista -> { }, error::setText);
    }

    private VBox formularioDeAlta() {
        rol.setItems(javafx.collections.FXCollections.observableArrayList(List.of(Rol.DOCTOR, Rol.RECEPCIONISTA)));
        rol.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Rol valor) {
                return valor == null ? "" : valor.etiqueta();
            }

            @Override
            public Rol fromString(final String texto) {
                return null;
            }
        });
        rol.valueProperty().bindBidirectional(vm.rol());
        rol.setMaxWidth(Double.MAX_VALUE);
        rol.getStyleClass().add("sx-selector");

        correo.textProperty().bindBidirectional(vm.correo());
        correo.setPromptText("Correo electrónico");
        nombre.textProperty().bindBidirectional(vm.nombre());
        nombre.setPromptText("Nombre");
        apellidos.textProperty().bindBidirectional(vm.apellidos());
        apellidos.setPromptText("Apellidos");
        cedula.textProperty().bindBidirectional(vm.cedula());
        cedula.setPromptText("Cédula (11 dígitos)");
        telefono.textProperty().bindBidirectional(vm.telefono());
        telefono.setPromptText("Teléfono (10 dígitos)");

        genero.setItems(javafx.collections.FXCollections.observableArrayList(List.of(Genero.values())));
        genero.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Genero valor) {
                return valor == null ? "" : valor.etiqueta();
            }

            @Override
            public Genero fromString(final String texto) {
                return null;
            }
        });
        genero.valueProperty().bindBidirectional(vm.genero());
        genero.setMaxWidth(Double.MAX_VALUE);
        genero.getStyleClass().add("sx-selector");

        fechaNacimiento.valueProperty().bindBidirectional(vm.fechaNacimiento());
        fechaNacimiento.setMaxWidth(Double.MAX_VALUE);
        fechaNacimiento.getStyleClass().add("sx-selector");

        especialidad.setItems(vm.especialidades());
        especialidad.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Especialidad valor) {
                return valor == null ? "" : valor.nombre();
            }

            @Override
            public Especialidad fromString(final String texto) {
                return null;
            }
        });
        especialidad.valueProperty().bindBidirectional(vm.especialidad());
        especialidad.setMaxWidth(Double.MAX_VALUE);
        especialidad.getStyleClass().add("sx-selector");
        especialidad.disableProperty().bind(vm.rol().isEqualTo(Rol.RECEPCIONISTA));

        crear.setOnAction(e -> ejecutar(vm::crear));

        final HBox fila1 = new HBox(10, rol, correo);
        final HBox fila2 = new HBox(10, nombre, apellidos);
        final HBox fila3 = new HBox(10, cedula, telefono);
        final HBox fila4 = new HBox(10, genero, fechaNacimiento, especialidad);
        for (final HBox fila : List.of(fila1, fila2, fila3, fila4)) {
            fila.setAlignment(Pos.CENTER_LEFT);
            for (final javafx.scene.Node nodo : fila.getChildren()) {
                HBox.setHgrow(nodo, Priority.ALWAYS);
            }
        }
        return new VBox(8, fila1, fila2, fila3, fila4, crear);
    }

    private static TableColumn<PersonalAdminViewModel.Fila, String> columna(final String titulo,
            final java.util.function.Function<PersonalAdminViewModel.Fila, String> valor) {
        final TableColumn<PersonalAdminViewModel.Fila, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        return columna;
    }

    private void ejecutar(final java.util.function.Supplier<com.saludxpert.ui.vm.Resultado<String>> accion) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, mensaje -> Acciones.ejecutar(vm::cargar, lista -> aviso.setText(mensaje),
                error::setText), error::setText);
    }
}
