package com.banca.platform.web;

import com.banca.platform.error.ErrorCodes;
import com.banca.platform.error.SolicitudInvalidaException;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Valida la paginacion recibida del cliente contra una lista blanca de propiedades ordenables y un tamano
 * maximo de pagina.
 *
 * <p>Control anti-inyeccion: nunca se traslada a la consulta una propiedad de ordenamiento arbitraria.
 */
public final class PaginacionSegura {

    private PaginacionSegura() {}

    /**
     * Devuelve una paginacion segura.
     *
     * @param pageable paginacion solicitada
     * @param permitidas propiedades por las que se permite ordenar
     * @param maxPageSize tamano maximo de pagina
     * @return paginacion validada con el tamano acotado
     * @throws SolicitudInvalidaException si se pide ordenar por una propiedad no permitida
     */
    public static Pageable validar(Pageable pageable, Set<String> permitidas, int maxPageSize) {
        for (Sort.Order order : pageable.getSort()) {
            if (!permitidas.contains(order.getProperty())) {
                throw new SolicitudInvalidaException(
                        ErrorCodes.SOLICITUD_INVALIDA, "Ordenamiento no permitido. Valores validos: " + permitidas);
            }
        }
        int size = Math.min(pageable.getPageSize(), maxPageSize);
        return PageRequest.of(pageable.getPageNumber(), size, pageable.getSort());
    }
}
