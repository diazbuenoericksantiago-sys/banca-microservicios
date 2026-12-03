package com.banca.cuenta.application.service;

import com.banca.cuenta.application.model.EventoCliente;
import com.banca.cuenta.application.port.in.SincronizarClienteUseCase;
import com.banca.cuenta.application.port.out.ClienteSnapshotRepositoryPort;
import com.banca.cuenta.application.port.out.CuentaRepositoryPort;
import com.banca.cuenta.application.port.out.EventoProcesadoPort;
import com.banca.cuenta.application.port.out.UnidadDeTrabajoPort;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import java.time.Clock;
import java.time.Instant;

/**
 * Mantiene la replica local de clientes a partir de sus eventos (consistencia eventual).
 *
 * <ul>
 *   <li>Idempotente: el id del evento se registra en la misma transaccion que sus efectos; un duplicado no hace
 *       nada.
 *   <li>Tolera desorden: solo se aplica una version mas nueva que la almacenada.
 *   <li>Si el cliente fue eliminado, sus cuentas se inactivan.
 * </ul>
 */
public class SincronizacionClienteService implements SincronizarClienteUseCase {

    private final ClienteSnapshotRepositoryPort clientes;
    private final CuentaRepositoryPort cuentas;
    private final EventoProcesadoPort procesados;
    private final UnidadDeTrabajoPort unidadDeTrabajo;
    private final Clock clock;

    /**
     * Crea el servicio.
     *
     * @param clientes replica local de clientes
     * @param cuentas repositorio de cuentas
     * @param procesados registro de eventos consumidos
     * @param unidadDeTrabajo limites transaccionales
     * @param clock reloj del sistema
     */
    public SincronizacionClienteService(
            ClienteSnapshotRepositoryPort clientes,
            CuentaRepositoryPort cuentas,
            EventoProcesadoPort procesados,
            UnidadDeTrabajoPort unidadDeTrabajo,
            Clock clock) {
        this.clientes = clientes;
        this.cuentas = cuentas;
        this.procesados = procesados;
        this.unidadDeTrabajo = unidadDeTrabajo;
        this.clock = clock;
    }

    @Override
    public boolean aplicar(EventoCliente evento) {
        return unidadDeTrabajo.enTransaccion(() -> {
            Instant ahora = clock.instant();
            if (!procesados.registrar(evento.eventoId(), ahora)) {
                return false;
            }
            boolean esMasNuevo = clientes.buscar(evento.clienteId())
                    .map(actual -> actual.esAnteriorA(evento.version()))
                    .orElse(true);
            if (esMasNuevo) {
                clientes.guardar(new ClienteSnapshot(
                        evento.clienteId(), evento.nombre(), evento.estado(), evento.eliminado(), evento.version()));
            }
            if (evento.eliminado()) {
                cuentas.inactivarDelCliente(evento.clienteId(), ahora);
            }
            return true;
        });
    }
}
