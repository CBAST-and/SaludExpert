package com.saludxpert.db;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Assigns the parameters of a query. */
@FunctionalInterface
public interface StatementBinder {

    /** For queries without parameters. */
    StatementBinder NONE = ps -> { };

    /**
     * @param ps statement whose placeholders are to be filled
     * @throws SQLException if a parameter cannot be set
     */
    void bind(PreparedStatement ps) throws SQLException;
}
