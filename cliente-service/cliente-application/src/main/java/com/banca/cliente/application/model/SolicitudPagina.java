package com.banca.cliente.application.model;

/**
 * Pagina y orden solicitados. El campo de orden llega ya validado contra una lista blanca.
 *
 * @param numero numero de pagina (desde 0)
 * @param tamano elementos por pagina
 * @param ordenarPor propiedad de orden permitida
 * @param ascendente sentido del orden
 */
public record SolicitudPagina(int numero, int tamano, String ordenarPor, boolean ascendente) {

    /** Valida los limites. */
    public SolicitudPagina {
        if (numero < 0 || tamano < 1) {
            throw new IllegalArgumentException("Pagina o tamano fuera de rango");
        }
    }
}
