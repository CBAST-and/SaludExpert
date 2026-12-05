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
 * Acceso JDBC mínimo y seguro: todas las consultas son parametrizadas, las
 * conexiones siempre se cierran y los errores se traducen a excepciones propias.
 * Reemplaza los campos conn, ps y rs compartidos que tenían los DAO originales.
 *
 * <p>Dentro de {@link #inTransaction(Supplier)} todas las llamadas del mismo hilo
 * comparten una sola conexión y se confirman o se deshacen juntas.
 */
public final class Jdbc {

    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    private final DataSource dataSource;
    private final ThreadLocal<Connection> transactionConnection = new ThreadLocal<>();

    public Jdbc(final DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @FunctionalInterface
    private interface ConnectionWork<R> {
        R run(Connection connection) throws SQLException;
    }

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

    public <T> Optional<T> queryOne(final String sql, final StatementBinder binder, final RowMapper<T> mapper) {
        final List<T> rows = query(sql, binder, mapper);
        if (rows.size() > 1) {
            throw new DbException("La consulta devolvió más de una fila donde se esperaba una.", null);
        }
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    /** Ejecuta INSERT, UPDATE o DELETE y devuelve las filas afectadas. */
    public int update(final String sql, final StatementBinder binder) {
        return withConnection(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                binder.bind(ps);
                return ps.executeUpdate();
            }
        });
    }

    /** Ejecuta un INSERT y devuelve la clave generada. */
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
     * Ejecuta el trabajo en una transacción. Si lanza una excepción se deshace todo.
     * Si ya hay una transacción en curso en este hilo, se une a ella.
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
