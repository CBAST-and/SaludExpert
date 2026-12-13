package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.ui.Tareas;
import com.saludxpert.ui.vm.ConfiguracionCentroViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Asistente de primer arranque, paso 2: configurar el centro (nombre, zona horaria, reglas de agendamiento y horario
 * semanal). Mismo marco que las demás pantallas de entrada; los campos van en un área con desplazamiento y el mensaje
 * de error y los botones quedan siempre visibles.
 */
public final class VistaConfiguracionCentro extends FormularioDeEntrada {

    private final ConfiguracionCentroViewModel vm;
    private final Runnable alTerminar;
    private final Button guardar = Componentes.botonPrimario("Guardar y continuar");

    private final TextField nombre = new TextField();
    private final ComboBox<String> zonaHoraria = new ComboBox<>();
    private final TextField duracionFranja = new TextField();
    private final TextField antelacionMinima = new TextField();
    private final TextField diasMaxAnticipacion = new TextField();
    private final TextField horasLimiteCancelacion = new TextField();
    private final TextField maxCitasPendientes = new TextField();

    /**
     * @param alTerminar qué hacer cuando el centro quedó configurado, o cuando se pulsa "Omitir por ahora" (en ese
     *                   caso el centro conserva la configuración con la que ya estaba)
     */
    public VistaConfiguracionCentro(final ConfiguracionCentroViewModel vm, final Runnable alTerminar,
            final Runnable alSalir) {
        super(new PanelMarca("Ya casi", "Cuéntanos cómo atiende tu centro médico."), alSalir);
        this.vm = vm;
        this.alTerminar = alTerminar;

        nombre.setPromptText("Nombre del centro");
        duracionFranja.setPromptText("Minutos");
        antelacionMinima.setPromptText("Minutos");
        diasMaxAnticipacion.setPromptText("Días");
        horasLimiteCancelacion.setPromptText("Horas");
        maxCitasPendientes.setPromptText("Citas");
        configurarZona();

        nombre.textProperty().bindBidirectional(vm.nombre());
        zonaHoraria.valueProperty().bindBidirectional(vm.zonaHoraria());
        duracionFranja.textProperty().bindBidirectional(vm.duracionFranja());
        antelacionMinima.textProperty().bindBidirectional(vm.antelacionMinima());
        diasMaxAnticipacion.textProperty().bindBidirectional(vm.diasMaxAnticipacion());
        horasLimiteCancelacion.textProperty().bindBidirectional(vm.horasLimiteCancelacion());
        maxCitasPendientes.textProperty().bindBidirectional(vm.maxCitasPendientes());

        final Label titulo = etiqueta("Datos del centro", "sx-titulo-formulario");
        titulo.setWrapText(true);
        final Label subtitulo = etiqueta("Paso 2 de 2. Revisa la propuesta inicial y ajústala a tu centro. "
                + "Cada día admite un tramo de atención.", "sx-subtitulo");

        final VBox contenido = new VBox(12,
                etiqueta("Nombre del centro", "sx-ayuda"), Componentes.campoSinIcono(nombre),
                etiqueta("Zona horaria (de ella salen \"hoy\" y \"ahora\")", "sx-ayuda"), zonaHoraria,
                etiqueta("Duración de cada cita (minutos)", "sx-ayuda"), Componentes.campoSinIcono(duracionFranja),
                etiqueta("Antelación mínima para pedir una cita (minutos)", "sx-ayuda"),
                Componentes.campoSinIcono(antelacionMinima),
                etiqueta("Días máximos de anticipación", "sx-ayuda"), Componentes.campoSinIcono(diasMaxAnticipacion),
                etiqueta("Horas límite para que un paciente cancele o mueva su cita", "sx-ayuda"),
                Componentes.campoSinIcono(horasLimiteCancelacion),
                etiqueta("Citas pendientes por paciente", "sx-ayuda"), Componentes.campoSinIcono(maxCitasPendientes),
                Componentes.espacio(4),
                etiqueta("Horario de atención (HH:mm)", "sx-ayuda"));
        for (final ConfiguracionCentroViewModel.DiaEditable dia : vm.dias()) {
            contenido.getChildren().add(filaDelDia(dia));
        }
        contenido.setPadding(new Insets(0, 12, 0, 0));

        final ScrollPane desplazamiento = new ScrollPane(contenido);
        desplazamiento.getStyleClass().add("sx-scroll");
        desplazamiento.setFitToWidth(true);
        desplazamiento.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazamiento.setMinHeight(0);
        VBox.setVgrow(desplazamiento, Priority.ALWAYS);

        guardar.setOnAction(e -> intentar());

        final Button omitir = Componentes.enlace("Omitir por ahora");
        omitir.setOnAction(e -> alTerminar.run());
        final HBox filaOmitir = new HBox(omitir);
        filaOmitir.setAlignment(Pos.CENTER);

        formulario.getChildren().addAll(
                Componentes.espacio(6), titulo, subtitulo, Componentes.espacio(6), desplazamiento,
                error, Componentes.espacio(4), guardar, filaOmitir);
    }

    private void configurarZona() {
        final List<String> zonas = new ArrayList<>(ConfiguracionCentroViewModel.zonasHorarias());
        final String actual = vm.zonaHoraria().get();
        if (actual != null && !zonas.contains(actual)) {
            zonas.add(0, actual);
        }
        zonaHoraria.setItems(FXCollections.observableArrayList(zonas));
        zonaHoraria.setMaxWidth(Double.MAX_VALUE);
        zonaHoraria.getStyleClass().add("sx-selector");
    }

    private static HBox filaDelDia(final ConfiguracionCentroViewModel.DiaEditable dia) {
        final CheckBox atiende = new CheckBox(dia.nombre());
        atiende.setMinWidth(110);
        atiende.setPrefWidth(110);
        atiende.selectedProperty().bindBidirectional(dia.atiende());

        final TextField desde = new TextField();
        final TextField hasta = new TextField();
        desde.textProperty().bindBidirectional(dia.desde());
        hasta.textProperty().bindBidirectional(dia.hasta());
        final HBox campoDesde = Componentes.campoSinIcono(desde);
        final HBox campoHasta = Componentes.campoSinIcono(hasta);
        for (final HBox campo : List.of(campoDesde, campoHasta)) {
            campo.setMinWidth(70);
            campo.setPrefWidth(70);
            campo.setMaxWidth(70);
            campo.disableProperty().bind(atiende.selectedProperty().not());
        }

        final HBox fila = new HBox(8, atiende, campoDesde, etiqueta("a", "sx-ayuda"), campoHasta);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    private void intentar() {
        mostrarError("");
        guardar.setDisable(true);
        guardar.setText("Guardando…");
        Tareas.enSegundoPlano(vm::guardar, this::terminar, causa -> {
            reactivar();
            mostrarError("Ocurrió un error inesperado. Intenta de nuevo.");
        });
    }

    private void terminar(final Resultado<ConfiguracionCentro> resultado) {
        if (resultado instanceof Resultado.Exito<ConfiguracionCentro>) {
            alTerminar.run();
        } else if (resultado instanceof Resultado.Fallo<ConfiguracionCentro> fallo) {
            reactivar();
            mostrarError(fallo.mensaje());
        }
    }

    private void reactivar() {
        guardar.setDisable(false);
        guardar.setText("Guardar y continuar");
    }
}
