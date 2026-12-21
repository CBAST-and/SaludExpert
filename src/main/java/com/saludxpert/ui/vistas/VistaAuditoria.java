package com.saludxpert.ui.vistas;

import static com.saludxpert.ui.vistas.Componentes.etiqueta;

import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.ui.vm.AuditoriaViewModel;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Administrator's audit section: the most recent audit lines with readable actions. */
public final class VistaAuditoria extends VBox {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Label error = etiqueta("", "sx-error");
    private final TableView<RegistroAuditoria> tabla = new TableView<>();
    private final Button actualizar = Componentes.botonSecundario("Actualizar");

    /**
     * @param vm view model wired to the services
     */
    public VistaAuditoria(final AuditoriaViewModel vm) {
        getStyleClass().add("sx-formulario");
        setSpacing(10);
        setPadding(new Insets(8, 0, 8, 0));

        tabla.setItems(vm.registros());
        tabla.setPlaceholder(etiqueta("No hay registros de auditoría.", "sx-ayuda"));
        tabla.getColumns().add(columna("Fecha", r -> FECHA.format(r.creadoEn()), 130));
        tabla.getColumns().add(columna("Usuario", r -> r.usuarioCorreo() == null ? "-" : r.usuarioCorreo(), 220));
        tabla.getColumns().add(columnaAccion());
        tabla.getColumns().add(columna("Entidad",
                r -> r.entidad() + (r.entidadId() == null ? "" : " #" + r.entidadId()), 150));
        tabla.getColumns().add(columna("Detalle", r -> r.detalle() == null ? "" : r.detalle(), 260));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        actualizar.setOnAction(e -> {
            error.setText("");
            Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
        });

        final VBox tarjeta = Componentes.tarjeta("Registro de auditoría",
                "Las " + AuditoriaViewModel.LIMITE + " líneas más recientes. Solo se agregan líneas: nunca se editan "
                        + "ni se borran.", actualizar, tabla);
        VBox.setVgrow(tarjeta, Priority.ALWAYS);

        getChildren().addAll(
                etiqueta("Auditoría", "sx-pagina-titulo"),
                etiqueta("Quién hizo qué y cuándo, con las " + AuditoriaViewModel.LIMITE + " líneas más recientes.",
                        "sx-subtitulo"),
                tarjeta,
                error);

        Acciones.ejecutar(vm::cargar, lista -> { }, error::setText);
    }

    private static TableColumn<RegistroAuditoria, String> columna(final String titulo,
            final Function<RegistroAuditoria, String> valor, final double ancho) {
        final TableColumn<RegistroAuditoria, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(f -> new SimpleStringProperty(valor.apply(f.getValue())));
        columna.setPrefWidth(ancho);
        return columna;
    }

    /** Action column shown as a colored pill with the Spanish label (raw code in the tooltip). */
    private static TableColumn<RegistroAuditoria, RegistroAuditoria> columnaAccion() {
        final TableColumn<RegistroAuditoria, RegistroAuditoria> columna = new TableColumn<>("Acción");
        columna.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue()));
        columna.setPrefWidth(190);
        columna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(final RegistroAuditoria registro, final boolean vacio) {
                super.updateItem(registro, vacio);
                if (vacio || registro == null) {
                    setGraphic(null);
                    return;
                }
                final Label insignia = etiqueta(registro.accion().etiqueta(), "sx-badge");
                insignia.getStyleClass().add(claseDeInsignia(registro.accion()));
                insignia.setTooltip(new Tooltip(registro.accion().name()));
                setGraphic(insignia);
            }
        });
        return columna;
    }

    private static String claseDeInsignia(final AccionAuditoria accion) {
        return switch (accion) {
            case INICIO_SESION, CREAR_CUENTA, CREAR_PRIMER_ADMIN, ACTIVAR_CUENTA -> "sx-badge-success";
            case INICIO_SESION_FALLIDO, DESACTIVAR_CUENTA, CANCELAR_CITA -> "sx-badge-danger";
            case CAMBIO_PASSWORD, RESTABLECER_PASSWORD, CONSULTA_FICHA_CLINICA, AGENDAR_CITA,
                    REPROGRAMAR_CITA, REGISTRAR_CONSULTA -> "sx-badge-info";
            default -> "sx-badge-neutral";
        };
    }
}
