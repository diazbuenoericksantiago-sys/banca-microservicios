package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.model.EstadoCuenta;
import com.banca.cuenta.domain.model.ClienteId;
import java.time.LocalDate;

/** Reporte "Estado de cuenta" (F4). */
public interface GenerarReporteUseCase {

    /**
     * Genera el reporte de un cliente para un rango de fechas.
     *
     * @param clienteId cliente
     * @param fechaInicio primer dia (inclusive)
     * @param fechaFin ultimo dia (inclusive)
     * @return estado de cuenta
     */
    EstadoCuenta generar(ClienteId clienteId, LocalDate fechaInicio, LocalDate fechaFin);
}
