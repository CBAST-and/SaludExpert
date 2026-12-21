package com.saludxpert.datos;

import com.saludxpert.db.Jdbc;
import com.saludxpert.db.Params;
import com.saludxpert.db.RowMapper;
import com.saludxpert.db.StatementBinder;
import com.saludxpert.dominio.CambiosPerfilPaciente;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevoPaciente;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Patient profiles ({@code pacientes}). Replaces v1's PacienteDAO and RegistrarseDB. */
public final class PacienteRepositorio {

    private static final String SELECT = "SELECT id, usuario_id, nombre, apellido, cedula, telefono, genero, "
            + "fecha_nacimiento, estatura_cm, peso_lb, tipo_sangre, nombre_seguro, direccion, enfermedades, "
            + "antecedentes, registrado_en FROM pacientes";

    private static final RowMapper<Paciente> MAPPER = rs -> {
        final String sangre = rs.getString("tipo_sangre");
        return new Paciente(
                rs.getLong("id"),
                rs.getLong("usuario_id"),
                rs.getString("nombre"),
                rs.getString("apellido"),
                new Cedula(rs.getString("cedula")),
                new Telefono(rs.getString("telefono")),
                Genero.valueOf(rs.getString("genero")),
                rs.getObject("fecha_nacimiento", LocalDate.class),
                Params.getInteger(rs, "estatura_cm"),
                rs.getBigDecimal("peso_lb"),
                sangre == null ? null : TipoSangre.desdeEtiqueta(sangre),
                rs.getString("nombre_seguro"),
                rs.getString("direccion"),
                rs.getString("enfermedades"),
                rs.getString("antecedentes"),
                rs.getObject("registrado_en", LocalDateTime.class));
    };

    private final Jdbc jdbc;

    /**
     * @param jdbc connection access
     */
    public PacienteRepositorio(final Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param id profile id
     * @return the patient, or empty if it does not exist
     */
    public Optional<Paciente> buscarPorId(final long id) {
        return jdbc.queryOne(SELECT + " WHERE id = ?", ps -> ps.setLong(1, id), MAPPER);
    }

    /**
     * @param usuarioId id of the owning account
     * @return the patient profile of that account, or empty
     */
    public Optional<Paciente> buscarPorUsuarioId(final long usuarioId) {
        return jdbc.queryOne(SELECT + " WHERE usuario_id = ?", ps -> ps.setLong(1, usuarioId), MAPPER);
    }

    /**
     * @param cedula normalized cedula
     * @return the patient with that cedula, or empty
     */
    public Optional<Paciente> buscarPorCedula(final Cedula cedula) {
        return jdbc.queryOne(SELECT + " WHERE cedula = ?", ps -> ps.setString(1, cedula.valor()), MAPPER);
    }

    /** @return every patient, ordered by last name and first name */
    public List<Paciente> listar() {
        return jdbc.query(SELECT + " ORDER BY apellido, nombre", StatementBinder.NONE, MAPPER);
    }

    /**
     * Searches patients for reception. If the text looks like a cedula (digits,
     * spaces and dashes only, at least 3 digits) it searches by partial cedula;
     * otherwise by full name. Case- and accent-insensitive, and % or _ are not
     * treated as wildcards.
     *
     * @param texto search text
     * @param limite maximum number of results
     * @return matching patients, ordered by last name and first name
     */
    public List<Paciente> buscar(final String texto, final int limite) {
        final String limpio = texto == null ? "" : texto.trim();
        final String digitos = limpio.replaceAll("[^0-9]", "");
        final boolean pareceCedula = !limpio.isEmpty() && limpio.matches("[0-9\\s-]+") && digitos.length() >= 3;
        final String donde = pareceCedula ? "cedula" : "CONCAT(nombre, ' ', apellido)";
        final String patron = Busqueda.contiene(pareceCedula ? digitos : limpio);
        return jdbc.query(SELECT + " WHERE " + donde + " LIKE ? ESCAPE '" + Busqueda.ESCAPE
                + "' ORDER BY apellido, nombre LIMIT ?", ps -> {
                    ps.setString(1, patron);
                    ps.setInt(2, limite);
                }, MAPPER);
    }

    /**
     * Updates the fields a patient may edit. Null optional values clear the column.
     *
     * @param id profile id
     * @param c  new contact and health data
     * @return true if the patient exists
     */
    public boolean actualizarPerfil(final long id, final CambiosPerfilPaciente c) {
        return jdbc.update("UPDATE pacientes SET telefono = ?, estatura_cm = ?, peso_lb = ?, tipo_sangre = ?, "
                + "nombre_seguro = ?, direccion = ?, enfermedades = ?, antecedentes = ? WHERE id = ?", ps -> {
                    ps.setString(1, c.telefono().valor());
                    Params.setInteger(ps, 2, c.estaturaCm());
                    Params.setDecimal(ps, 3, c.pesoLb());
                    Params.setString(ps, 4, c.tipoSangre() == null ? null : c.tipoSangre().etiqueta());
                    Params.setString(ps, 5, c.nombreSeguro());
                    Params.setString(ps, 6, c.direccion());
                    Params.setString(ps, 7, c.enfermedades());
                    Params.setString(ps, 8, c.antecedentes());
                    ps.setLong(9, id);
                }) > 0;
    }

    /**
     * @param id       profile id
     * @param telefono new phone
     * @return true if the patient exists
     */
    public boolean actualizarTelefono(final long id, final Telefono telefono) {
        return jdbc.update("UPDATE pacientes SET telefono = ? WHERE id = ?", ps -> {
            ps.setString(1, telefono.valor());
            ps.setLong(2, id);
        }) > 0;
    }

    /**
     * Creates a patient profile for an existing account. To create account and
     * profile together, call both repositories inside {@link Jdbc#inTransaction}.
     *
     * @param usuarioId id of the owning account
     * @param nuevo     validated profile data
     * @return the stored patient with its generated id
     * @throws com.saludxpert.db.ClaveDuplicadaException if the cedula or the account already has a profile
     */
    public Paciente insertar(final long usuarioId, final NuevoPaciente nuevo) {
        final long id = jdbc.insert("INSERT INTO pacientes (usuario_id, nombre, apellido, cedula, telefono, genero, "
                + "fecha_nacimiento, estatura_cm, peso_lb, tipo_sangre, nombre_seguro, direccion, enfermedades, "
                + "antecedentes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", ps -> {
                    ps.setLong(1, usuarioId);
                    ps.setString(2, nuevo.nombre());
                    ps.setString(3, nuevo.apellido());
                    ps.setString(4, nuevo.cedula().valor());
                    ps.setString(5, nuevo.telefono().valor());
                    ps.setString(6, nuevo.genero().name());
                    ps.setObject(7, nuevo.fechaNacimiento());
                    Params.setInteger(ps, 8, nuevo.estaturaCm());
                    Params.setDecimal(ps, 9, nuevo.pesoLb());
                    Params.setString(ps, 10, nuevo.tipoSangre() == null ? null : nuevo.tipoSangre().etiqueta());
                    Params.setString(ps, 11, nuevo.nombreSeguro());
                    Params.setString(ps, 12, nuevo.direccion());
                    Params.setString(ps, 13, nuevo.enfermedades());
                    Params.setString(ps, 14, nuevo.antecedentes());
                });
        return buscarPorId(id).orElseThrow(() -> new IllegalStateException("El paciente recién creado no se encuentra."));
    }
}
