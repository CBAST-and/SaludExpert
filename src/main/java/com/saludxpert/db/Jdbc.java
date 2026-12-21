package com.saludxpert.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import javax.sql.DataSource;

/**
 * Minimal, safe JDBC access: every query is parameterized, connections are
 * always closed, and errors are translated into typed exceptions. Replaces the
 * shared conn, ps and rs fields the original DAOs had.
 *
 * <p>Inside {@link #inTransaction(Supplier)} all calls from the same thread
 * share one connection and are committed or rolled back together.
 */
public final class Jdbc {

    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final DataSource dataSource;
    private final ThreadLocal<Connection> transactionConnection = new ThreadLocal<>();

    /**
     * @param dataSource connection source (pool)
     */
    public Jdbc(final DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @FunctionalInterface
    private interface ConnectionWork<R> {
        R run(Connection connection) throws SQLException;
    }

    /**
     * Runs a SELECT and maps every row.
     *
     * @param <T>    mapped row type
     * @param sql    parameterized query
     * @param binder assigns the parameters
     * @param mapper converts each row
     * @return all mapped rows (possibly empty)
     */
    public <T> List<T> query(final String sql, final StatementBinder binder, final RowMapper<T> mapper) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    final List<T> rows = new ArrayList<>();
                    while (rs.next()) {
                        rows.add(mapper.map(rs));
                    }
                    return rows;
                }
            }
        });
    }

    /**
     * Runs a SELECT expected to return at most one row.
     *
     * @param <T>    mapped row type
     * @param sql    parameterized query
     * @param binder assigns the parameters
     * @param mapper converts the row
     * @return the mapped row, or empty
     * @throws DbException if the query returns more than one row
     */
    public <T> Optional<T> queryOne(final String sql, final StatementBinder binder, final RowMapper<T> mapper) {
        final List<T> rows = query(sql, binder, mapper);
        if (rows.size() > 1) {
            throw new DbException("La consulta devolvió más de una fila donde se esperaba una.", null);
        }
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    /**
     * Runs INSERT, UPDATE or DELETE.
     *
     * @param sql    parameterized statement
     * @param binder assigns the parameters
     * @return affected rows
     */
    public int update(final String sql, final StatementBinder binder) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                return ps.executeUpdate();
            }
        });
    }

    /**
     * Runs an INSERT and returns the generated key.
     *
     * @param sql    parameterized statement
     * @param binder assigns the parameters
     * @return the generated key
     * @throws DbException if the statement returns no generated key
     */
    public long insert(final String sql, final StatementBinder binder) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                binder.bind(ps);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("El INSERT no devolvió una clave generada.");
                    }
                    return keys.getLong(1);
                }
            }
        });
    }

    /**
     * Runs the work in a transaction. If it throws, everything is rolled back.
     * If a transaction is already open in this thread, it joins it.
     *
     * @param <T>  result type
     * @param work the unit of work
     * @return the work's result
     */
    public <T> T inTransaction(final Supplier<T> work) {
        if (transactionConnection.get() != null) {
            return work.get();
        }
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            transactionConnection.set(connection);
            try {
                final T result = work.get();
                connection.commit();
                return result;
            } catch (RuntimeException | Error e) {
                rollbackQuietly(connection, e);
                throw e;
            } finally {
                transactionConnection.remove();
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /**
     * Transactional variant for work without a result.
     *
     * @param work the unit of work
     */
    public void runInTransaction(final Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }

    private <R> R withConnection(final ConnectionWork<R> work) {
        final Connection inTransaction = transactionConnection.get();
        try {
            if (inTransaction != null) {
                return work.run(inTransaction);
            }
            try (Connection connection = dataSource.getConnection()) {
                return work.run(connection);
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    private static void rollbackQuietly(final Connection connection, final Throwable original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }

    private static DbException translate(final SQLException e) {
        if (e.getErrorCode() == MYSQL_DUPLICATE_ENTRY) {
            return new ClaveDuplicadaException(e);
        }
        return new DbException("Error al acceder a la base de datos.", e);
    }
}
