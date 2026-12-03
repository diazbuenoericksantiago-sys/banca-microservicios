package com.banca.cuenta.application.port.out;

import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Movimiento;
import com.banca.cuenta.domain.model.MovimientoId;
import java.util.Optional;

/** Persistencia de movimientos. */
public interface MovimientoRepositoryPort {

    /**
     * Guarda un movimiento.
     *
     * @param movimiento movimiento
     * @return movimiento guardado
     */
    Movimiento guardar(Movimiento movimiento);

    /**
     * Busca un movimiento junto con el titular de su cuenta.
     *
     * @param movimientoId identificador
     * @return movimiento y titular, si existe
     */
    Optional<MovimientoConTitular> buscar(MovimientoId movimientoId);

    /**
     * Indica si un movimiento ya tiene reverso.
     *
     * @param movimientoId movimiento original
     * @return {@code true} si ya fue revertido
     */
    boolean tieneReverso(MovimientoId movimientoId);

    /**
     * Busca movimientos por criterios.
     *
     * @param filtro criterios
     * @param solicitud pagina y orden
     * @return pagina de movimientos
     */
    Pagina<Movimiento> listar(FiltroMovimientos filtro, SolicitudPagina solicitud);

    /**
     * Movimiento con el titular de su cuenta, para el chequeo de propiedad.
     *
     * @param movimiento movimiento
     * @param titular titular de la cuenta
     */
    record MovimientoConTitular(Movimiento movimiento, ClienteId titular) {}
}
