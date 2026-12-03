package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.application.model.FilaReporte;
import com.banca.cuenta.application.port.out.ReporteQueryPort;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** Adaptador de la consulta del estado de cuenta. */
@Component
public class ReportePersistenceAdapter implements ReporteQueryPort {

    private final CuentaJpaRepository cuentas;

    /**
     * Crea el adaptador.
     *
     * @param cuentas repositorio de cuentas
     */
    public ReportePersistenceAdapter(CuentaJpaRepository cuentas) {
        this.cuentas = cuentas;
    }

    @Override
    public List<FilaReporte> estadoDeCuenta(ClienteId clienteId, Instant desde, Instant hasta) {
        return cuentas.estadoDeCuenta(clienteId.valor(), desde, hasta).stream()
                .map(ReportePersistenceAdapter::aFila)
                .toList();
    }

    static FilaReporte aFila(FilaReporteProyeccion p) {
        FilaReporte.Detalle detalle = p.movimientoId() == null
                ? null
                : new FilaReporte.Detalle(
                        new MovimientoId(p.movimientoId()),
                        p.fecha(),
                        new Dinero(p.valor()),
                        new Dinero(p.saldo()),
                        p.descripcion());
        return new FilaReporte(
                new NumeroCuenta(p.numeroCuenta()),
                p.tipo(),
                new Dinero(p.saldoInicial()),
                new Dinero(p.saldoDisponible()),
                p.estado(),
                detalle);
    }
}
