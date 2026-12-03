package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.domain.model.MovimientoId;

/** Consultas de movimientos, restringidas al titular salvo para administradores. */
public interface ConsultarMovimientoUseCase {

    /**
     * Obtiene un movimiento.
     *
     * @param movimientoId identificador
     * @return movimiento
     */
    MovimientoResultado obtener(MovimientoId movimientoId);

    /**
     * Busca movimientos.
     *
     * @param filtro criterios
     * @param solicitud pagina y orden
     * @return pagina de movimientos
     */
    Pagina<MovimientoResultado> listar(FiltroMovimientos filtro, SolicitudPagina solicitud);
}
