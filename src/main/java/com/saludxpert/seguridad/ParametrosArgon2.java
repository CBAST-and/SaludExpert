package com.saludxpert.seguridad;

/**
 * Parámetros de coste de Argon2id. Se guardan dentro de cada hash, así que se pueden subir en el
 * futuro sin invalidar los hashes existentes: al iniciar sesión se detecta el hash anticuado y se
 * reemplaza por uno nuevo.
 *
 * @param memoriaKiB   memoria que usa cada verificación, en KiB
 * @param iteraciones  número de pasadas
 * @param paralelismo  hilos
 */
public record ParametrosArgon2(int memoriaKiB, int iteraciones, int paralelismo) {

    /** Mínimo que Argon2 admite es 8 KiB por hilo; el máximo protege de hashes corruptos que pidan gigas. */
    public static final int MEMORIA_MAXIMA_KIB = 262_144;

    /**
     * Producción: 64 MiB, 3 pasadas, 1 hilo (unos 200 ms por verificación). Supera el mínimo que
     * recomienda OWASP (19 MiB, 2 pasadas, 1 hilo).
     */
    public static final ParametrosArgon2 PRODUCCION = new ParametrosArgon2(65_536, 3, 1);

    /** Solo para pruebas: casi instantáneo y sin ninguna protección real. */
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
