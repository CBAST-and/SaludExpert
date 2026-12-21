package com.saludxpert.seguridad;

/**
 * Argon2id cost parameters. They are stored inside each hash, so they can be
 * raised in the future without invalidating existing hashes: on login an
 * outdated hash is detected and replaced with a new one.
 *
 * @param memoriaKiB  memory each verification uses, in KiB
 * @param iteraciones number of passes
 * @param paralelismo threads
 */
public record ParametrosArgon2(int memoriaKiB, int iteraciones, int paralelismo) {

    /** Argon2 accepts at least 8 KiB per thread; the maximum protects against corrupt hashes asking for gigabytes. */
    public static final int MEMORIA_MAXIMA_KIB = 262_144;

    /**
     * Production: 64 MiB, 3 passes, 1 thread (about 200 ms per verification).
     * Exceeds OWASP's recommended minimum (19 MiB, 2 passes, 1 thread).
     */
    public static final ParametrosArgon2 PRODUCCION = new ParametrosArgon2(65_536, 3, 1);

    /** Tests only: nearly instant, with no real protection. */
    public static final ParametrosArgon2 PRUEBAS = new ParametrosArgon2(64, 1, 1);

    public ParametrosArgon2 {
        if (paralelismo < 1 || paralelismo > 8) {
            throw new IllegalArgumentException("El paralelismo debe estar entre 1 y 8.");
        }
        if (iteraciones < 1 || iteraciones > 10) {
            throw new IllegalArgumentException("Las iteraciones deben estar entre 1 y 10.");
        }
        if (memoriaKiB < 8 * paralelismo || memoriaKiB > MEMORIA_MAXIMA_KIB) {
            throw new IllegalArgumentException("La memoria debe estar entre " + (8 * paralelismo) + " y "
                    + MEMORIA_MAXIMA_KIB + " KiB.");
        }
    }
}
