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
 * Crea y verifica hashes Argon2id (Bouncy Castle), en el formato estándar PHC:
 * {@code $argon2id$v=19$m=65536,t=3,p=1$<sal>$<hash>}.
 *
 * <p>Argon2id es la primera opción de OWASP para guardar contraseñas: necesita mucha memoria, lo que
 * encarece los ataques con GPU. A diferencia de BCrypt (que usaba la v1), no corta la contraseña en
 * 72 bytes. Una prueba comprueba este código contra un vector de referencia del proyecto Argon2.
 */
public final class PasswordService {

    private static final int LARGO_SAL = 16;
    private static final int LARGO_HASH = 32;
    private static final int LARGO_SAL_MINIMO = 8;
    private static final int LARGO_HASH_MINIMO = 16;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final ParametrosArgon2 parametros;
    private volatile PasswordHash hashFalso;

    public PasswordService(final ParametrosArgon2 parametros) {
        this.parametros = Objects.requireNonNull(parametros, "parametros");
    }

    public static PasswordService produccion() {
        return new PasswordService(ParametrosArgon2.PRODUCCION);
    }

    private record Decodificado(ParametrosArgon2 parametros, byte[] sal, byte[] hash) {
    }

    public PasswordHash hash(final String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía.");
        }
        final byte[] sal = new byte[LARGO_SAL];
        ALEATORIO.nextBytes(sal);
        final byte[] resultado = calcular(password, sal, parametros, LARGO_HASH);
        return new PasswordHash(codificar(parametros, sal, resultado));
    }

    /** Verifica con los parámetros guardados en el propio hash. Un hash ilegible simplemente no verifica. */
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

    /** ¿Este hash se hizo con parámetros distintos de los actuales (o es ilegible)? Conviene reemplazarlo. */
    public boolean necesitaRehash(final PasswordHash hash) {
        try {
            final Decodificado d = decodificar(hash.valor());
            return !d.parametros().equals(parametros) || d.sal().length != LARGO_SAL || d.hash().length != LARGO_HASH;
        } catch (RuntimeException e) {
            return true;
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
