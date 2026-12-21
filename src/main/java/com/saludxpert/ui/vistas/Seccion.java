package com.saludxpert.ui.vistas;

import java.util.function.Supplier;
import javafx.scene.Parent;

/**
 * One entry of the main panel's side navigation.
 *
 * @param titulo    label shown in the navigation
 * @param contenido creates the section content; it is called again every time
 *                  the section is opened, so each visit reloads fresh data
 */
public record Seccion(String titulo, Supplier<Parent> contenido) {
}
