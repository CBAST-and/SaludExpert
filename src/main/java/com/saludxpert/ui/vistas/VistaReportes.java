package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.ui.vm.ReportesViewModel;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Administrator's reports: appointment counts per doctor and per day for a date range. */
public final class VistaReportes extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ReportesViewModel vm;
    private final Label error = etiqueta("", "sx-error");
    private final Label aviso = etiqueta("", "sx-aviso");
    private final DatePicker desde = new DatePicker();
    private final DatePicker hasta = new DatePicker();
    private final Button generar = Componentes.botonSecundario("Generar reporte");
    private final TableView<CitasPorDoctor> tablaDoctores = new TableView<>();
    private final TableView<CitasPorDia> tablaDias = new TableView<>();

    /**
     * @param vm view model wired to the services
     */
    public VistaReportes(final ReportesViewModel vm) {
        this.vm = vm;
        getStyleClass().add("sx-formulario");
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        desde.valueProperty().bindBidirectional(vm.desde());
        desde.getStyleClass().add("sx-selector");
        desde.setPrefWidth(170);
        hasta.valueProperty().bindBidirectional(vm.hasta());
        hasta.getStyleClass().add("sx-selector");
        hasta.setPrefWidth(170);
        generar.setOnAction(e -> ejecutar());

        final HBox rango = new HBox(12,
                Componentes.etiquetado("Desde", desde),
                Componentes.etiquetado("Hasta", hasta),
                generar);
        rango.setAlignment(Pos.BOTTOM_LEFT);

        tablaDoctores.setItems(vm.porDoctor());
        tablaDoctores.setPlaceholder(etiqueta("No hay citas en ese rango.", "sx-ayuda"));
        tablaDoctores.getColumns().add(columna("Doctor", CitasPorDoctor::doctorNombre, 180));
        tablaDoctores.getColumns().add(columna("Especialidad", CitasPorDoctor::especialidad, 130));
        tablaDoctores.getColumns().add(columna("Total", r -> String.valueOf(r.total()), 60));
        tablaDoctores.getColumns().add(columna("Atendidas", r -> String.valueOf(r.atendidas()), 70));
        tablaDoctores.getColumns().add(columna("Canceladas", r -> String.valueOf(r.canceladas()), 80));
        tablaDoctores.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tablaDoctores.setMinHeight(220);
        VBox.setVgrow(tablaDoctores, Priority.ALWAYS);

        tablaDias.setItems(vm.porDia());
        tablaDias.setPlaceholder(etiqueta("No hay citas en ese rango.", "sx-ayuda"));
        tablaDias.getColumns().add(columna("Fecha", d -> FECHA.format(d.fecha()), 110));
        tablaDias.getColumns().add(columna("Total", d -> String.valueOf(d.total()), 70));
        tablaDias.getColumns().add(columna("Canceladas", d -> String.valueOf(d.canceladas()), 90));
        tablaDias.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tablaDias.setMinHeight(220);
        VBox.setVgrow(tablaDias, Priority.ALWAYS);

        final VBox tarjetaDoctores = Componentes.tarjeta("Citas por doctor", null, tablaDoctores);
        VBox.setVgrow(tarjetaDoctores, Priority.ALWAYS);
        HBox.setHgrow(tarjetaDoctores, Priority.ALWAYS);
        final VBox tarjetaDias = Componentes.tarjeta("Citas por día", null, tablaDias);
        VBox.setVgrow(tarjetaDias, Priority.ALWAYS);
        HBox.setHgrow(tarjetaDias, Priority.ALWAYS);

        final HBox tablas = new HBox(16, tarjetaDoctores, tarjetaDias);
        VBox.setVgrow(tablas, Priority.ALWAYS);

        getChildren().addAll(
                etiqueta("Reportes", "sx-pagina-titulo"),
                etiqueta("Elige el rango de fechas y genera el reporte de citas.", "sx-subtitulo"),
                Componentes.tarjeta("Rango del reporte", null, rango),
                tablas,
                error, aviso);

        final LocalDate hoy = LocalDate.now();
        vm.desde().set(hoy.withDayOfMonth(1));
        vm.hasta().set(hoy);
        ejecutar();
    }

    private static <T> TableColumn<T, String> columna(final String titulo,
            final Function<T, String> valor, final double ancho) {
        final TableColumn<T, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
        return columna;
    }

    private void ejecutar() {
        error.setText("");
        aviso.setText("");
        Acciones.ejecutar(vm::cargar, doctores ->
                aviso.setText(doctores == 0 ? "" : "Reporte generado."), error::setText);
    }
}
