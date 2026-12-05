package com.saludxpert.seguridad;

import com.saludxpert.dominio.PasswordHash;
import org.mindrot.jbcrypt.BCrypt;

/**
 * Crea y verifica hashes BCrypt (jBCrypt, la misma biblioteca de la v1).
 *
 * <p>jBCrypt solo mira los primeros 72 bytes de la contraseña: por eso
 * {@link PoliticaPassword} no admite contraseñas más largas.
 */
public final class PasswordService {

    /** Coste de producción: unos 300 ms por verificación, lo bastante lento para frenar la fuerza bruta. */
    public static final int COSTE_PRODUCCION = 12;

    private static final int COSTE_MIN = 4;
    private static final int COSTE_MAX = 16;

    private final int coste;
    private volatile PasswordHash hashFalso;

    /** El coste bajo solo se usa en pruebas. */
    public PasswordService(final int coste) {
        if (coste < COSTE_MIN || coste > COSTE_MAX) {
            throw new IllegalArgumentException("El coste de BCrypt debe estar entre " + COSTE_MIN + " y " + COSTE_MAX);
        }
        this.coste = coste;
    }

    public static PasswordService produccion() {
        return new PasswordService(COSTE_PRODUCCION);
    }

    public PasswordHash hash(final String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía.");
        }
        return new PasswordHash(BCrypt.hashpw(password, BCrypt.gensalt(coste)));
    }

    public boolean verificar(final String password, final PasswordHash hash) {
        if (password == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(password, hash.valor());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Gasta el mismo tiempo que una verificación real. Se usa cuando el correo no existe, para que
     * medir cuánto tarda el login no revele qué correos están registrados.
     */
    public void verificarContraFalso(final String password) {
        PasswordHash falso = hashFalso;
        if (falso == null) {
            falso = hash("contraseña-falsa-solo-para-igualar-tiempos");
            hashFalso = falso;
        }
        verificar(password, falso);
    }
}
