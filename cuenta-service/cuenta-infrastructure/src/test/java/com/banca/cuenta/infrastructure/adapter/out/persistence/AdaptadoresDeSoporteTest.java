package com.banca.cuenta.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.banca.cuenta.application.model.FilaReporte;
import com.banca.cuenta.application.model.RegistroIdempotencia;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.TipoCuenta;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdaptadoresDeSoporteTest {

    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    private static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);

    @Mock
    private ClienteSnapshotJpaRepository snapshots;

    @Mock
    private EventoProcesadoJpaRepository procesados;

    @Mock
    private IdempotenciaJpaRepository idempotencia;

    @Mock
    private CuentaJpaRepository cuentas;

    @Test
    void elSnapshotDelClienteSeCreaOActualizaConLaHoraDelServicio() {
        ClienteId id = new ClienteId(UUID.randomUUID());
        ClienteSnapshotEntity existente = new ClienteSnapshotEntity(id.valor());
        existente.actualizar("Jose Lema", true, false, 1, AHORA);
        when(snapshots.findById(id.valor())).thenReturn(Optional.empty(), Optional.of(existente));
        ClienteSnapshotPersistenceAdapter adapter = new ClienteSnapshotPersistenceAdapter(snapshots, RELOJ);

        adapter.guardar(new ClienteSnapshot(id, "Jose Lema", true, false, 1));
        Optional<ClienteSnapshot> leido = adapter.buscar(id);

        ArgumentCaptor<ClienteSnapshotEntity> guardado = ArgumentCaptor.forClass(ClienteSnapshotEntity.class);
        verify(snapshots).save(guardado.capture());
        assertThat(guardado.getValue().getClienteId()).isEqualTo(id.valor());
        assertThat(guardado.getValue().getNombre()).isEqualTo("Jose Lema");
        assertThat(guardado.getValue().getVersionCliente()).isEqualTo(1);
        assertThat(leido).contains(new ClienteSnapshot(id, "Jose Lema", true, false, 1));
    }

    @Test
    void elRegistroDeEventosDistingueDuplicados() {
        UUID evento = UUID.randomUUID();
        when(procesados.registrar(evento, AHORA)).thenReturn(1, 0);
        EventoProcesadoPersistenceAdapter adapter = new EventoProcesadoPersistenceAdapter(procesados);

        assertThat(adapter.registrar(evento, AHORA)).isTrue();
        assertThat(adapter.registrar(evento, AHORA)).isFalse();
    }

    @Test
    void laIdempotenciaSeGuardaYRecuperaPorSujetoYClave() {
        UUID clave = UUID.randomUUID();
        MovimientoId movimiento = MovimientoId.nuevo();
        RegistroIdempotencia registro = new RegistroIdempotencia("sujeto-1", clave, "a".repeat(64), movimiento, AHORA);
        IdempotenciaPersistenceAdapter adapter = new IdempotenciaPersistenceAdapter(idempotencia);
        when(idempotencia.findById(new IdempotenciaEntity.Clave("sujeto-1", clave)))
                .thenReturn(Optional.of(
                        new IdempotenciaEntity("sujeto-1", clave, "a".repeat(64), movimiento.valor(), AHORA)));

        adapter.guardar(registro);

        verify(idempotencia).save(any(IdempotenciaEntity.class));
        assertThat(adapter.buscar("sujeto-1", clave)).contains(registro);
    }

    @Test
    void elReporteConvierteFilasConYSinMovimiento() {
        ClienteId id = new ClienteId(UUID.randomUUID());
        UUID movimiento = UUID.randomUUID();
        Instant desde = AHORA.minusSeconds(86_400);
        when(cuentas.estadoDeCuenta(id.valor(), desde, AHORA))
                .thenReturn(List.of(
                        new FilaReporteProyeccion(
                                "478758",
                                TipoCuenta.AHORROS,
                                new BigDecimal("2000.00"),
                                new BigDecimal("1425.00"),
                                true,
                                movimiento,
                                AHORA,
                                new BigDecimal("-575.00"),
                                new BigDecimal("1425.00"),
                                "Retiro de 575"),
                        new FilaReporteProyeccion(
                                "585545",
                                TipoCuenta.CORRIENTE,
                                new BigDecimal("1000.00"),
                                new BigDecimal("1000.00"),
                                true,
                                null,
                                null,
                                null,
                                null,
                                null)));

        List<FilaReporte> filas = new ReportePersistenceAdapter(cuentas).estadoDeCuenta(id, desde, AHORA);

        assertThat(filas).hasSize(2);
        assertThat(filas.get(0).movimiento().valor()).isEqualTo(Dinero.de("-575"));
        assertThat(filas.get(0).movimiento().movimientoId()).isEqualTo(new MovimientoId(movimiento));
        assertThat(filas.get(1).movimiento()).isNull();
        assertThat(filas.get(1).tipo()).isEqualTo(TipoCuenta.CORRIENTE);
    }

    @Test
    void laLimpiezaEliminaRegistrosVencidosSegunSuRetencion() {
        when(idempotencia.eliminarAntesDe(AHORA.minus(Duration.ofHours(24)))).thenReturn(3);
        when(procesados.eliminarAntesDe(AHORA.minus(Duration.ofDays(7)))).thenReturn(2);

        int eliminados = new LimpiezaProgramada(
                        idempotencia, procesados, RELOJ, Duration.ofHours(24), Duration.ofDays(7))
                .limpiar();

        assertThat(eliminados).isEqualTo(5);
    }
}
