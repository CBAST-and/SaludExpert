package com.saludxpert.db;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;

/** Helpers to read and write columns that may be NULL. */
public final class Params {

    private Params() {
    }

    /**
     * Sets a string parameter, or SQL NULL when the value is null.
     *
     * @param ps    statement
     * @param index parameter position (1-based)
     * @param value value, or null
     * @throws SQLException if the parameter cannot be set
     */
    public static void setString(final PreparedStatement ps, final int index, final String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }

    /**
     * Sets an integer parameter, or SQL NULL when the value is null.
     *
     * @param ps    statement
     * @param index parameter position (1-based)
     * @param value value, or null
     * @throws SQLException if the parameter cannot be set
     */
    public static void setInteger(final PreparedStatement ps, final int index, final Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    /**
     * Sets a decimal parameter, or SQL NULL when the value is null.
     *
     * @param ps    statement
     * @param index parameter position (1-based)
     * @param value value, or null
     * @throws SQLException if the parameter cannot be set
     */
    public static void setDecimal(final PreparedStatement ps, final int index, final BigDecimal value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.DECIMAL);
        } else {
            ps.setBigDecimal(index, value);
        }
    }

    /**
     * Sets a date parameter, or SQL NULL when the value is null.
     *
     * @param ps    statement
     * @param index parameter position (1-based)
     * @param value value, or null
     * @throws SQLException if the parameter cannot be set
     */
    public static void setFecha(final PreparedStatement ps, final int index, final LocalDate value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.DATE);
        } else {
            ps.setObject(index, value);
        }
    }

    /**
     * Reads an integer column that may be NULL.
     *
     * @param rs     result set on the current row
     * @param column column name
     * @return the value, or null if the column is NULL
     * @throws SQLException if the column cannot be read
     */
    public static Integer getInteger(final ResultSet rs, final String column) throws SQLException {
        final int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
