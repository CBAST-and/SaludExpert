package com.saludxpert.db;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Converts the current row of a {@link ResultSet} into an object.
 *
 * @param <T> type produced from the row
 */
@FunctionalInterface
public interface RowMapper<T> {

    /**
     * @param rs result set positioned on the row to map
     * @return the mapped object
     * @throws SQLException if reading a column fails
     */
    T map(ResultSet rs) throws SQLException;
}
