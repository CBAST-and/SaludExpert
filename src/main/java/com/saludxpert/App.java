package com.saludxpert;

import java.net.URL;
import java.util.Objects;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Ventana de arranque de la Etapa 1. Su único propósito es comprobar que el
 * proyecto compila y se ejecuta en cualquier IDE, y que el tema (tokens de
 * diseño) y los recursos originales se cargan correctamente.
 * Las pantallas reales llegan en la Etapa 6.
 */
public final class App extends Application {

    private static final String BASE = "/com/saludxpert/";
    private static final double WINDOW_WIDTH = 730;
    private static final double WINDOW_HEIGHT = 500;
    private static final String TAGLINE = "Citas rápidas, salud eficiente.";

    @Override
    public void start(final Stage stage) {
        final ImageView logo = new ImageView(loadImage("images/sxp_logo.png"));
        logo.setPreserveRatio(true);
        logo.setFitHeight(140);

        final Label title = new Label("SaludXpert");
        title.getStyleClass().add("sx-title");

        final Label tagline = new Label(TAGLINE);
        tagline.getStyleClass().add("sx-tagline");

        final VBox root = new VBox(16, logo, title, tagline);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(24));
        root.getStyleClass().add("sx-splash");

        final Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
        scene.getStylesheets().add(resource("css/tokens.css").toExternalForm());
        scene.getStylesheets().add(resource("css/theme.css").toExternalForm());

        stage.setTitle("SaludXpert");
        stage.getIcons().add(loadImage("images/sxp_logo.png"));
        stage.setScene(scene);
        stage.show();
    }

    private static URL resource(final String relativePath) {
        return Objects.requireNonNull(
                App.class.getResource(BASE + relativePath),
                "Recurso no encontrado: " + relativePath);
    }

    private static Image loadImage(final String relativePath) {
        return new Image(resource(relativePath).toExternalForm());
    }
}
