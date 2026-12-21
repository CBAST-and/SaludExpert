package com.saludxpert.seguridad;

import com.saludxpert.dominio.PasswordHash;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

/**
 * Creates and verifies Argon2id hashes (Bouncy Castle) in the standard PHC
 * format: {@code $argon2id$v=19$m=65536,t=3,p=1$<salt>$<hash>}.
 *
 * <p>Argon2id is OWASP's first choice for storing passwords: it needs a lot of
 * memory, which makes GPU attacks expensive. Unlike BCrypt (used by v1) it does
 * not truncate the password at 72 bytes. A test checks this code against a
 * reference vector from the Argon2 project.
 */
public final class PasswordService {

    private static final int LARGO_SAL = 16;
    private static final int LARGO_HASH = 32;
    private static final int LARGO_SAL_MINIMO = 8;
    private static final int LARGO_HASH_MINIMO = 16;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final ParametrosArgon2 parametros;
    private volatile PasswordHash hashFalso;

    /**
     * @param parametros cost parameters to use for new hashes
     */
    public PasswordService(final ParametrosArgon2 parametros) {
        this.parametros = Objects.requireNonNull(parametros, "parametros");
    }

    /** @return a service with the production parameters */
    public static PasswordService produccion() {
        return new PasswordService(ParametrosArgon2.PRODUCCION);
    }

    private record Decodificado(ParametrosArgon2 parametros, byte[] sal, byte[] hash) {
    }

    /**
     * Hashes a password with a fresh random salt.
     *
     * @param password plain-text password (must not be empty)
     * @return the Argon2id hash
     * @throws IllegalArgumentException if the password is null or empty
     */
    public PasswordHash hash(final String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía.");
        }
        final byte[] sal = new byte[LARGO_SAL];
        ALEATORIO.nextBytes(sal);
        final byte[] resultado = calcular(password, sal, parametros, LARGO_HASH);
        return new PasswordHash(codificar(parametros, sal, resultado));
    }

    /**
     * Verifies a password using the parameters stored in the hash itself. An
     * unreadable hash simply does not verify.
     *
     * @param password plain-text candidate
     * @param hash     stored hash
     * @return true only if the password matches
     */
    public boolean verificar(final String password, final PasswordHash hash) {
        if (password == null) {
            return false;
        }
        final Decodificado d;
        try {
            d = decodificar(hash.valor());
        } catch (RuntimeException e) {
            return false;
        }
        final byte[] calculado = calcular(password, d.sal(), d.parametros(), d.hash().length);
        return MessageDigest.isEqual(calculado, d.hash());
    }

    /**
     * Whether this hash was made with different parameters than the current ones
     * (or is unreadable). It should then be replaced.
     *
     * @param hash stored hash
     * @return true if a rehash is advisable
     */
    public boolean necesitaRehash(final PasswordHash hash) {
        try {
            final Decodificado d = decodificar(hash.valor());
            return !d.parametros().equals(parametros) || d.sal().length != LARGO_SAL || d.hash().length != LARGO_HASH;
        } catch (RuntimeException e) {
            return true;
        }
    }

    /**
     * Spends the same time as a real verification. Used when the email does not
     * exist, so that measuring login time does not reveal which emails are registered.
     *
     * @param password candidate to check against a throwaway hash
     */
    public void verificarContraFalso(final String password) {
        PasswordHash falso = hashFalso;
        if (falso == null) {
            falso = hash("contraseña-falsa-solo-para-igualar-tiempos");
            hashFalso = falso;
        }
        verificar(password, falso);
    }

    private static byte[] calcular(final String password, final byte[] sal, final ParametrosArgon2 p, final int largo) {
        final Argon2Parameters argon = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withIterations(p.iteraciones())
                .withMemoryAsKB(p.memoriaKiB())
                .withParallelism(p.paralelismo())
                .withSalt(sal)
                .build();
        final Argon2BytesGenerator generador = new Argon2BytesGenerator();
        generador.init(argon);
        final byte[] entrada = password.getBytes(StandardCharsets.UTF_8);
        final byte[] salida = new byte[largo];
        generador.generateBytes(entrada, salida);
        // Best-effort wipe of the plain-text copy in memory.
        Arrays.fill(entrada, (byte) 0);
        return salida;
    }

    private static String codificar(final ParametrosArgon2 p, final byte[] sal, final byte[] hash) {
        final Base64.Encoder base64 = Base64.getEncoder().withoutPadding();
        return "$argon2id$v=19$m=" + p.memoriaKiB() + ",t=" + p.iteraciones() + ",p=" + p.paralelismo()
                + "$" + base64.encodeToString(sal) + "$" + base64.encodeToString(hash);
    }

    private static Decodificado decodificar(final String valor) {
        final String[] partes = valor.split("\\$", -1);
        if (partes.length != 6 || !partes[0].isEmpty() || !"argon2id".equals(partes[1]) || !"v=19".equals(partes[2])) {
            throw new IllegalArgumentException("Formato de hash no reconocido.");
        }
        final String[] ajustes = partes[3].split(",", -1);
        if (ajustes.length != 3 || !ajustes[0].startsWith("m=") || !ajustes[1].startsWith("t=")
                || !ajustes[2].startsWith("p=")) {
            throw new IllegalArgumentException("Parámetros de hash no reconocidos.");
        }
        final ParametrosArgon2 p = new ParametrosArgon2(
                Integer.parseInt(ajustes[0].substring(2)),
                Integer.parseInt(ajustes[1].substring(2)),
                Integer.parseInt(ajustes[2].substring(2)));
        final byte[] sal = Base64.getDecoder().decode(partes[4]);
        final byte[] hash = Base64.getDecoder().decode(partes[5]);
        if (sal.length < LARGO_SAL_MINIMO || hash.length < LARGO_HASH_MINIMO) {
            throw new IllegalArgumentException("Sal o hash demasiado cortos.");
        }
        return new Decodificado(p, sal, hash);
    }
}
