package com.banca.cuenta.application.port.out;

import com.banca.cuenta.application.model.FilaReporte;
import com.banca.cuenta.domain.model.ClienteId;
import java.time.Instant;
import java.util.List;

/** Consulta de lectura del estado de cuenta (CQRS-lite: no pasa por los agregados). */
public interface ReporteQueryPort {

    /**
     * Cuentas del cliente con sus movimientos en el periodo, en una sola consulta.
     *
     * @param clienteId cliente
     * @param desde instante inicial (inclusive)
     * @param hasta instante final (exclusivo)
     * @return filas ordenadas por cuenta y fecha
     */
    List<FilaReporte> estadoDeCuenta(ClienteId clienteId, Instant desde, Instant hasta);
}
