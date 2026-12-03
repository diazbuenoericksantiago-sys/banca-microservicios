package com.banca.cliente.application.port.out;

import java.util.function.Supplier;

/**
 * Limites transaccionales de los casos de uso (patron Unit of Work).
 *
 * <p>La capa de aplicacion decide que es atomico sin depender de Spring; infraestructura lo implementa con
 * transacciones de base de datos.
 */
public interface UnidadDeTrabajoPort {

    /**
     * Ejecuta un trabajo de escritura de forma atomica.
     *
     * @param trabajo trabajo a ejecutar
     * @param <T> tipo del resultado
     * @return resultado del trabajo
     */
    <T> T enTransaccion(Supplier<T> trabajo);

    /**
     * Ejecuta un trabajo de solo lectura (puede usar una replica de lectura).
     *
     * @param trabajo trabajo a ejecutar
     * @param <T> tipo del resultado
     * @return resultado del trabajo
     */
    <T> T soloLectura(Supplier<T> trabajo);

    /**
     * Ejecuta un trabajo de escritura sin resultado.
     *
     * @param trabajo trabajo a ejecutar
     */
    default void ejecutar(Runnable trabajo) {
        enTransaccion(() -> {
            trabajo.run();
            return Boolean.TRUE;
        });
    }
}
