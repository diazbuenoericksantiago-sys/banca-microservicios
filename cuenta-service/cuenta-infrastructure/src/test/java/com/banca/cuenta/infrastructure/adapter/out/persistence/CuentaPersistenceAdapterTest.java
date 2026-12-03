package com.banca.cuenta.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class CuentaPersistenceAdapterTest {

    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    private static final ClienteId TITULAR = new ClienteId(UUID.randomUUID());
    private static final NumeroCuenta NUMERO = new NumeroCuenta("478758");

    @Mock
    private CuentaJpaRepository repository;

    private CuentaPersistenceAdapter adapter() {
        return new CuentaPersistenceAdapter(repository);
    }

    static CuentaEntity fila(String numero, UUID titular) {
        CuentaEntity entity = new CuentaEntity();
        entity.setNumeroCuenta(numero);
        entity.setTipo(TipoCuenta.AHORROS);
        entity.setSaldoInicial(new BigDecimal("2000.00"));
        entity.setSaldoDisponible(new BigDecimal("1425.00"));
        entity.setEstado(true);
        entity.setClienteId(titular);
        entity.setCreadoEn(AHORA);
        entity.setActualizadoEn(AHORA);
        return entity;
    }

    @Test
    void guardaUnaCuentaNuevaCopiandoSusDatosYLaReconstituye() {
        Cuenta cuenta = Cuenta.abrir(NUMERO, TipoCuenta.AHORROS, Dinero.de("2000"), true, TITULAR, AHORA);
        when(repository.findByNumeroCuenta("478758")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Cuenta guardada = adapter().guardar(cuenta);

        ArgumentCaptor<CuentaEntity> entity = ArgumentCaptor.forClass(CuentaEntity.class);
        verify(repository).saveAndFlush(entity.capture());
        CuentaEntity fila = entity.getValue();
        assertThat(fila.getNumeroCuenta()).isEqualTo("478758");
        assertThat(fila.getTipo()).isEqualTo(TipoCuenta.AHORROS);
        assertThat(fila.getSaldoInicial()).isEqualByComparingTo("2000");
        assertThat(fila.getSaldoDisponible()).isEqualByComparingTo("2000");
        assertThat(fila.isEstado()).isTrue();
        assertThat(fila.getClienteId()).isEqualTo(TITULAR.valor());
        assertThat(fila.getCreadoEn()).isEqualTo(AHORA);
        assertThat(fila.getActualizadoEn()).isEqualTo(AHORA);
        assertThat(guardada.getNumero()).isEqualTo(NUMERO);
        assertThat(guardada.getAuditoria().version()).isZero();
    }

    @Test
    void actualizaLaFilaExistente() {
        CuentaEntity existente = fila("478758", TITULAR.valor());
        Cuenta cuenta = CuentaPersistenceAdapter.aDominio(existente);
        cuenta.registrarMovimiento(Dinero.de("-425"), null, AHORA);
        when(repository.findByNumeroCuenta("478758")).thenReturn(Optional.of(existente));
        when(repository.saveAndFlush(existente)).thenReturn(existente);

        Cuenta guardada = adapter().guardar(cuenta);

        assertThat(existente.getSaldoDisponible()).isEqualByComparingTo("1000");
        assertThat(guardada.getSaldoDisponible()).isEqualTo(Dinero.de("1000"));
    }

    @Test
    void buscaBloqueaYVerificaExistencia() {
        when(repository.findByNumeroCuenta("478758")).thenReturn(Optional.of(fila("478758", TITULAR.valor())));
        when(repository.bloquearPorNumero("478758")).thenReturn(Optional.empty());
        when(repository.existsByNumeroCuenta("478758")).thenReturn(true);

        assertThat(adapter().buscar(NUMERO))
                .get()
                .extracting(Cuenta::getSaldoDisponible)
                .isEqualTo(Dinero.de("1425"));
        assertThat(adapter().bloquear(NUMERO)).isEmpty();
        assertThat(adapter().existe(NUMERO)).isTrue();
    }

    @Test
    void listaTodasOLasDelTitularConOrdenPermitidoYDesempatePorId() {
        when(repository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(fila("478758", TITULAR.valor())), Pageable.ofSize(5), 6));
        when(repository.findByClienteId(eq(TITULAR.valor()), any()))
                .thenReturn(new PageImpl<>(List.of(), Pageable.ofSize(5), 0));

        Pagina<Cuenta> todas = adapter().listar(null, new SolicitudPagina(0, 5, "creadoEn", false));
        Pagina<Cuenta> delTitular = adapter().listar(TITULAR, new SolicitudPagina(1, 5, "inyeccion;--", true));

        assertThat(todas.contenido()).hasSize(1);
        assertThat(todas.totalElementos()).isEqualTo(6);
        assertThat(delTitular.contenido()).isEmpty();
        ArgumentCaptor<Pageable> paginas = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(paginas.capture());
        assertThat(paginas.getValue().getSort()).containsExactly(Sort.Order.desc("creadoEn"), Sort.Order.asc("id"));
        verify(repository).findByClienteId(eq(TITULAR.valor()), paginas.capture());
        assertThat(paginas.getValue().getSort()).containsExactly(Sort.Order.asc("numeroCuenta"), Sort.Order.asc("id"));
    }

    @Test
    void inactivaLasCuentasDelTitular() {
        when(repository.inactivarDelCliente(TITULAR.valor(), AHORA)).thenReturn(2);

        assertThat(adapter().inactivarDelCliente(TITULAR, AHORA)).isEqualTo(2);
    }
}
