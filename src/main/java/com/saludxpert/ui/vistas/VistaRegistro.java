package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.PrimerArranqueViewModel;
import com.saludxpert.ui.vm.RegistroViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Patient registration screen (self-registration). Same frame as login; since
 * the form is long, the fields sit in a scrollable area while the error message
 * and the button stay visible.
 */
public final class VistaRegistro extends FormularioDeEntrada {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final RegistroViewModel vm;
    private final Runnable alRegistrar;
    private final Button crear = Componentes.botonPrimario("Crear cuenta");

    private final TextField correo = new TextField();
    private final Componentes.ContrasenaCampo password = Componentes.campoContrasena("Contraseña");
    private final Componentes.ContrasenaCampo confirmacion = Componentes.campoContrasena("Repite la contraseña");
    private final TextField nombre = new TextField();
    private final TextField apellido = new TextField();
    private final TextField cedula = new TextField();
    private final TextField telefono = new TextField();
    private final ComboBox<Genero> genero = selector("Selecciona", Arrays.asList(Genero.values()), Genero::etiqueta);
    private final DatePicker fechaNacimiento = new DatePicker();
    private final TextField estatura = new TextField();
    private final TextField peso = new TextField();
    private final ComboBox<TipoSangre> tipoSangre =
            selector("Selecciona", Arrays.asList(TipoSangre.values()), TipoSangre::etiqueta);
    private final TextField seguro = new TextField();
    private final TextField direccion = new TextField();
    private final TextArea enfermedades = new TextArea();
    private final TextArea antecedentes = new TextArea();

    /**
     * @param vm          view model bound to the fields
     * @param alRegistrar what to do when the account was created successfully
     * @param alVolver    what to do when "Volver al inicio de sesión" is pressed
     * @param alSalir     what to run when the window is closed
     */
    public VistaRegistro(final RegistroViewModel vm, final Runnable alRegistrar, final Runnable alVolver,
            final Runnable alSalir) {
        super(new PanelMarca("¡Bienvenido!", "Crea tu cuenta y agenda tus citas en minutos."), alSalir);
        this.vm = vm;
        this.alRegistrar = alRegistrar;

        correo.setPromptText("Correo electrónico");
        nombre.setPromptText("Nombre");
        apellido.setPromptText("Apellido");
        cedula.setPromptText("Cédula (11 dígitos)");
        telefono.setPromptText("Teléfono (10 dígitos)");
        estatura.setPromptText("Estatura en cm (opcional)");
        peso.setPromptText("Peso en libras (opcional)");
        seguro.setPromptText("Seguro médico (opcional)");
        direccion.setPromptText("Dirección (opcional)");
        enfermedades.setPromptText("Enfermedades (opcional)");
        antecedentes.setPromptText("Antecedentes (opcional)");
        for (final TextArea area : List.of(enfermedades, antecedentes)) {
            area.setPrefRowCount(2);
            area.setWrapText(true);
        }
        configurarFecha();

        correo.textProperty().bindBidirectional(vm.correo());
        password.campo().textProperty().bindBidirectional(vm.password());
        confirmacion.campo().textProperty().bindBidirectional(vm.confirmacion());
        nombre.textProperty().bindBidirectional(vm.nombre());
        apellido.textProperty().bindBidirectional(vm.apellido());
        cedula.textProperty().bindBidirectional(vm.cedula());
        telefono.textProperty().bindBidirectional(vm.telefono());
        genero.valueProperty().bindBidirectional(vm.genero());
        fechaNacimiento.valueProperty().bindBidirectional(vm.fechaNacimiento());
        estatura.textProperty().bindBidirectional(vm.estatura());
        peso.textProperty().bindBidirectional(vm.peso());
        tipoSangre.valueProperty().bindBidirectional(vm.tipoSangre());
        seguro.textProperty().bindBidirectional(vm.seguro());
        direccion.textProperty().bindBidirectional(vm.direccion());
        enfermedades.textProperty().bindBidirectional(vm.enfermedades());
        antecedentes.textProperty().bindBidirectional(vm.antecedentes());

        final Label titulo = etiqueta("Crea tu cuenta", "sx-titulo-formulario");
        final Label subtitulo = etiqueta("Los datos con aviso \"opcional\" puedes completarlos después en tu perfil.",
                "sx-subtitulo");
        final Label requisitos = etiqueta("Contraseña: " + PrimerArranqueViewModel.REQUISITOS_PASSWORD, "sx-ayuda");

        final VBox contenido = new VBox(12,
                Componentes.campo("email.png", correo), password, confirmacion, requisitos,
                Componentes.campo("usuario.png", nombre), Componentes.campo("usuario.png", apellido),
                Componentes.campo("cedula.png", cedula), Componentes.campo("telefono.png", telefono),
                etiqueta("Género", "sx-ayuda"), genero,
                etiqueta("Fecha de nacimiento", "sx-ayuda"), fechaNacimiento,
                Componentes.campoSinIcono(estatura), Componentes.campoSinIcono(peso),
                etiqueta("Tipo de sangre (opcional)", "sx-ayuda"), tipoSangre,
                Componentes.campoSinIcono(seguro), Componentes.campoSinIcono(direccion),
                Componentes.campoSinIcono(enfermedades), Componentes.campoSinIcono(antecedentes));
        contenido.setPadding(new Insets(0, 12, 0, 0));

        final ScrollPane desplazamiento = new ScrollPane(contenido);
        desplazamiento.getStyleClass().add("sx-scroll");
        desplazamiento.setFitToWidth(true);
        desplazamiento.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazamiento.setMinHeight(0);
        VBox.setVgrow(desplazamiento, Priority.ALWAYS);

        crear.setOnAction(e -> intentar());

        final Button volver = Componentes.enlace("Volver al inicio de sesión");
        volver.setOnAction(e -> alVolver.run());
        final HBox filaVolver = new HBox(volver);
        filaVolver.setAlignment(Pos.CENTER);

        formulario.getChildren().addAll(
                Componentes.espacio(6), titulo, subtitulo, Componentes.espacio(6), desplazamiento,
                error, Componentes.espacio(4), crear, filaVolver);
    }

    /** Configures the date picker with a strict dd/MM/yyyy converter. */
    private void configurarFecha() {
        fechaNacimiento.setPromptText("dd/mm/aaaa");
        fechaNacimiento.setMaxWidth(Double.MAX_VALUE);
        fechaNacimiento.getStyleClass().add("sx-selector");
        fechaNacimiento.setConverter(new StringConverter<>() {
            @Override
            public String toString(final LocalDate fecha) {
                return fecha == null ? "" : FORMATO_FECHA.format(fecha);
            }

            @Override
            public LocalDate fromString(final String texto) {
                if (texto == null || texto.isBlank()) {
                    return null;
                }
                try {
                    return LocalDate.parse(texto.trim(), FORMATO_FECHA);
                } catch (DateTimeParseException e) {
                    // An unparseable text simply leaves the value empty; the domain reports what is missing.
                    return null;
                }
            }
        });
    }

    /** A combo box whose items are displayed with the given label function. */
    private static <T> ComboBox<T> selector(final String indicacion, final List<T> opciones,
            final Function<T, String> etiqueta) {
        final ComboBox<T> combo = new ComboBox<>(FXCollections.observableArrayList(opciones));
        combo.setPromptText(indicacion);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.getStyleClass().add("sx-selector");
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(final T valor) {
                return valor == null ? "" : etiqueta.apply(valor);
            }

            @Override
            public T fromString(final String texto) {
                return null;
            }
        });
        return combo;
    }

    /** Runs the registration off the UI thread, disabling the button meanwhile. */
    private void intentar() {
        mostrarError("");
        crear.setDisable(true);
        crear.setText("Creando…");
        Tareas.enSegundoPlano(vm::registrar, this::terminar, causa -> {
            reactivar();
            mostrarError("Ocurrió un error inesperado. Intenta de nuevo.");
        });
    }

    private void terminar(final Resultado<Paciente> resultado) {
        if (resultado instanceof Resultado.Exito<Paciente>) {
            alRegistrar.run();
        } else if (resultado instanceof Resultado.Fallo<Paciente> fallo) {
            reactivar();
            mostrarError(fallo.mensaje());
        }
    }

    private void reactivar() {
        crear.setDisable(false);
        crear.setText("Crear cuenta");
    }
}
