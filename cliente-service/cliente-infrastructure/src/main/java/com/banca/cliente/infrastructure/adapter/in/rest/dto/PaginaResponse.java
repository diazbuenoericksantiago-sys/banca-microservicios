package com.banca.cliente.infrastructure.adapter.in.rest.dto;

import java.util.List;

/**
 * Pagina de resultados.
 *
 * @param contenido elementos
 * @param pagina numero de pagina (desde 0)
 * @param tamano tamano de pagina
 * @param totalElementos total de elementos
 * @param totalPaginas total de paginas
 * @param <T> tipo de elemento
 */
public record PaginaResponse<T>(List<T> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {}
