package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Rol;
import com.saludxpert.ui.vm.PersonalAdminViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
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
    private final Button desactivar = Componentes.botonPeligro("Desactivar");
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
        getStyleClass().add("sx-formulario");
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.filas());
        tabla.setPlaceholder(etiqueta("Todavía no hay personal registrado.", "sx-ayuda"));
        tabla.getColumns().add(columna("Tipo", PersonalAdminViewModel.Fila::tipo, 120));
        tabla.getColumns().add(columna("Nombre", PersonalAdminViewModel.Fila::nombre, 220));
        tabla.getColumns().add(columna("Correo", PersonalAdminViewModel.Fila::correo, 260));
        tabla.getColumns().add(columna("Activa", f -> f.activo() ? "Sí" : "No", 90));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setMinHeight(200);
        VBox.setVgrow(tabla, Priority.ALWAYS);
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

        final VBox tarjetaPersonal = Componentes.tarjeta("Personal",
                "Gestiona las cuentas y da de alta a doctores y recepcionistas.",
                tabla, acciones, temporal);
        VBox.setVgrow(tarjetaPersonal, Priority.ALWAYS);

        final VBox tarjetaAlta = Componentes.tarjeta("Nueva cuenta",
                "Registra nuevo personal en el sistema.", formularioDeAlta());

        getChildren().addAll(
                etiqueta("Personal", "sx-pagina-titulo"),
                etiqueta("Gestiona las cuentas y da de alta a doctores y recepcionistas.", "sx-subtitulo"),
                tarjetaPersonal,
                tarjetaAlta,
                error, aviso);

        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
        Acciones.ejecutar(vm::cargarEspecialidades, lista -> { }, error::setText);
    }

    private VBox formularioDeAlta() {
        rol.setItems(FXCollections.observableArrayList(List.of(Rol.DOCTOR, Rol.RECEPCIONISTA)));
        rol.setConverter(convertidor(Rol::etiqueta));
        rol.valueProperty().bindBidirectional(vm.rol());
        rol.setMaxWidth(Double.MAX_VALUE);
        rol.setPromptText("Selecciona el tipo de cuenta");
        rol.getStyleClass().add("sx-selector");

        correo.textProperty().bindBidirectional(vm.correo());
        correo.setPromptText("ejemplo@saludxpert.com");
        nombre.textProperty().bindBidirectional(vm.nombre());
        nombre.setPromptText("Ej. Sebastián");
        apellidos.textProperty().bindBidirectional(vm.apellidos());
        apellidos.setPromptText("Ej. Pilier Mércé");
        cedula.textProperty().bindBidirectional(vm.cedula());
        cedula.setPromptText("001-XXXXXXXX-X");
        telefono.textProperty().bindBidirectional(vm.telefono());
        telefono.setPromptText("809-XXX-XXXX");

        genero.setItems(FXCollections.observableArrayList(List.of(Genero.values())));
        genero.setConverter(convertidor(Genero::etiqueta));
        genero.valueProperty().bindBidirectional(vm.genero());
        genero.setMaxWidth(Double.MAX_VALUE);
        genero.setPromptText("Selecciona un sexo");
        genero.getStyleClass().add("sx-selector");

        fechaNacimiento.valueProperty().bindBidirectional(vm.fechaNacimiento());
        fechaNacimiento.setMaxWidth(Double.MAX_VALUE);
        fechaNacimiento.setPromptText("DD/MM/AAAA");
        fechaNacimiento.getStyleClass().add("sx-selector");

        especialidad.setItems(vm.especialidades());
        especialidad.setConverter(convertidor(Especialidad::nombre));
        especialidad.valueProperty().bindBidirectional(vm.especialidad());
        especialidad.setMaxWidth(Double.MAX_VALUE);
        especialidad.setPromptText("Selecciona una especialidad");
        especialidad.getStyleClass().add("sx-selector");
        especialidad.disableProperty().bind(vm.rol().isEqualTo(Rol.RECEPCIONISTA));

        crear.setOnAction(e -> ejecutar(vm::crear));
        crear.setMaxWidth(Region.USE_PREF_SIZE);
        crear.setMinWidth(150);
        final HBox pie = new HBox(crear);
        pie.setAlignment(Pos.CENTER_RIGHT);

        final GridPane cuadricula = new GridPane();
        cuadricula.setHgap(16);
        cuadricula.setVgap(12);
        for (int i = 0; i < 2; i++) {
            final ColumnConstraints mitad = new ColumnConstraints();
            mitad.setPercentWidth(50);
            mitad.setHgrow(Priority.ALWAYS);
            cuadricula.getColumnConstraints().add(mitad);
        }
        int fila = 0;
        cuadricula.add(Componentes.etiquetado("Tipo de cuenta", rol), 0, fila);
        cuadricula.add(Componentes.etiquetado("Correo electrónico", Componentes.campoSinIcono(correo)), 1, fila);
        fila++;
        cuadricula.add(Componentes.etiquetado("Nombre", Componentes.campoSinIcono(nombre)), 0, fila);
        cuadricula.add(Componentes.etiquetado("Apellidos", Componentes.campoSinIcono(apellidos)), 1, fila);
        fila++;
        cuadricula.add(Componentes.etiquetado("Cédula", Componentes.campoSinIcono(cedula)), 0, fila);
        cuadricula.add(Componentes.etiquetado("Teléfono", Componentes.campoSinIcono(telefono)), 1, fila);
        fila++;
        cuadricula.add(Componentes.etiquetado("Especialidad", especialidad), 0, fila);
        cuadricula.add(Componentes.etiquetado("Fecha de nacimiento", fechaNacimiento), 1, fila);
        fila++;
        cuadricula.add(Componentes.etiquetado("Sexo", genero), 0, fila);

        return new VBox(12, cuadricula, pie);
    }

    private static <T> TableColumn<PersonalAdminViewModel.Fila, String> columna(final String titulo,
            final Function<PersonalAdminViewModel.Fila, String> valor, final double ancho) {
        final TableColumn<PersonalAdminViewModel.Fila, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
        return columna;
    }

    private static <T> StringConverter<T> convertidor(final Function<T, String> etiqueta) {
        return new StringConverter<>() {
            @Override
            public String toString(final T valor) {
                return valor == null ? "" : etiqueta.apply(valor);
            }

            @Override
            public T fromString(final String texto) {
                return null;
            }
        };
    }

    private void ejecutar(final Supplier<Resultado<String>> accion) {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(accion, mensaje -> Acciones.ejecutar(vm::cargar, lista -> aviso.setText(mensaje),
                error::setText), error::setText);
    }
}
