package com.saludxpert.db;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Asigna los parámetros de una consulta. */
@FunctionalInterface
public interface StatementBinder {

    /** Para consultas sin parámetros. */
    StatementBinder NONE = ps -> { };

    void bind(PreparedStatement ps) throws SQLException;
}
