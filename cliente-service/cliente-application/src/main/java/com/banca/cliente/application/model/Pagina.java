package com.banca.cliente.application.model;

import java.util.List;
import java.util.function.Function;

/**
 * Pagina de resultados, independiente del framework de persistencia.
 *
 * @param contenido elementos de la pagina
 * @param numero numero de pagina (desde 0)
 * @param tamano tamano de pagina solicitado
 * @param totalElementos total de elementos en todas las paginas
 * @param <T> tipo de elemento
 */
public record Pagina<T>(List<T> contenido, int numero, int tamano, long totalElementos) {

    /** Copia defensiva del contenido. */
    public Pagina {
        contenido = List.copyOf(contenido);
    }

    /**
     * Total de paginas.
     *
     * @return cantidad de paginas
     */
    public int totalPaginas() {
        return tamano == 0 ? 0 : (int) Math.ceil((double) totalElementos / tamano);
    }

    /**
     * Transforma el contenido conservando la paginacion.
     *
     * @param funcion transformacion
     * @param <R> tipo resultante
     * @return pagina transformada
     */
    public <R> Pagina<R> map(Function<? super T, ? extends R> funcion) {
        List<R> transformado = contenido.stream().<R>map(funcion).toList();
        return new Pagina<>(transformado, numero, tamano, totalElementos);
    }
}
