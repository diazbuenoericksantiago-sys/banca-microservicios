package com.banca.cuenta.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.out.MovimientoRepositoryPort.MovimientoConTitular;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.Movimiento;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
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
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class MovimientoPersistenceAdapterTest {

    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    private static final UUID TITULAR = UUID.randomUUID();

    @Mock
    private MovimientoJpaRepository repository;

    @Mock
    private CuentaJpaRepository cuentas;

    private MovimientoPersistenceAdapter adapter() {
        return new MovimientoPersistenceAdapter(repository, cuentas);
    }

    private static Movimiento retiro() {
        Cuenta cuenta = CuentaPersistenceAdapter.aDominio(CuentaPersistenceAdapterTest.fila("478758", TITULAR));
        return cuenta.registrarMovimiento(Dinero.de("-575"), null, AHORA);
    }

    private static MovimientoEntity fila(UUID reversoDe) {
        MovimientoEntity entity = new MovimientoEntity();
        entity.setMovimientoId(UUID.randomUUID());
        entity.setCuenta(CuentaPersistenceAdapterTest.fila("478758", TITULAR));
        entity.setFecha(AHORA);
        entity.setTipo(TipoMovimiento.RETIRO);
        entity.setValor(new BigDecimal("-575.00"));
        entity.setSaldo(new BigDecimal("850.00"));
        entity.setDescripcion("Retiro de 575");
        entity.setReversoDe(reversoDe);
        return entity;
    }

    @Test
    void guardaUnMovimientoNuevoAsociadoASuCuenta() {
        Movimiento movimiento = retiro();
        CuentaEntity cuenta = CuentaPersistenceAdapterTest.fila("478758", TITULAR);
        when(repository.findByMovimientoId(movimiento.getMovimientoId().valor()))
                .thenReturn(Optional.empty());
        when(cuentas.findByNumeroCuenta("478758")).thenReturn(Optional.of(cuenta));
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Movimiento guardado = adapter().guardar(movimiento);

        ArgumentCaptor<MovimientoEntity> entity = ArgumentCaptor.forClass(MovimientoEntity.class);
        verify(repository).saveAndFlush(entity.capture());
        MovimientoEntity fila = entity.getValue();
        assertThat(fila.getMovimientoId())
                .isEqualTo(movimiento.getMovimientoId().valor());
        assertThat(fila.getCuenta()).isSameAs(cuenta);
        assertThat(fila.getFecha()).isEqualTo(AHORA);
        assertThat(fila.getTipo()).isEqualTo(TipoMovimiento.RETIRO);
        assertThat(fila.getValor()).isEqualByComparingTo("-575");
        assertThat(fila.getSaldo()).isEqualByComparingTo("850");
        assertThat(fila.getDescripcion()).isEqualTo("Retiro de 575");
        assertThat(fila.getReversoDe()).isNull();
        assertThat(guardado.getMovimientoId()).isEqualTo(movimiento.getMovimientoId());
    }

    @Test
    void guardaUnReversoConSuReferencia() {
        Cuenta cuenta = CuentaPersistenceAdapter.aDominio(CuentaPersistenceAdapterTest.fila("478758", TITULAR));
        Movimiento original = cuenta.registrarMovimiento(Dinero.de("-575"), null, AHORA);
        Movimiento reverso = cuenta.revertir(original, AHORA);
        when(repository.findByMovimientoId(any())).thenReturn(Optional.empty());
        when(cuentas.findByNumeroCuenta("478758"))
                .thenReturn(Optional.of(CuentaPersistenceAdapterTest.fila("478758", TITULAR)));
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Movimiento guardado = adapter().guardar(reverso);

        assertThat(guardado.getReversoDe()).isEqualTo(original.getMovimientoId());
    }

    @Test
    void soloActualizaLaDescripcionDeUnMovimientoExistente() {
        MovimientoEntity existente = fila(null);
        Movimiento movimiento = MovimientoPersistenceAdapter.aDominio(existente);
        movimiento.cambiarDescripcion("Retiro en cajero");
        when(repository.findByMovimientoId(existente.getMovimientoId())).thenReturn(Optional.of(existente));
        when(repository.saveAndFlush(existente)).thenReturn(existente);

        adapter().guardar(movimiento);

        assertThat(existente.getDescripcion()).isEqualTo("Retiro en cajero");
        verify(cuentas, never()).findByNumeroCuenta(any());
    }

    @Test
    void unMovimientoSinCuentaPersistidaEsUnErrorDeProgramacion() {
        Movimiento movimiento = retiro();
        when(repository.findByMovimientoId(any())).thenReturn(Optional.empty());
        when(cuentas.findByNumeroCuenta("478758")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adapter().guardar(movimiento)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void buscaConElTitularDeLaCuentaYDetectaReversos() {
        UUID original = UUID.randomUUID();
        MovimientoEntity reverso = fila(original);
        when(repository.findByMovimientoId(reverso.getMovimientoId())).thenReturn(Optional.of(reverso));
        when(repository.existsByReversoDe(original)).thenReturn(true);

        Optional<MovimientoConTitular> encontrado = adapter().buscar(new MovimientoId(reverso.getMovimientoId()));

        assertThat(encontrado).isPresent();
        assertThat(encontrado.get().titular()).isEqualTo(new ClienteId(TITULAR));
        assertThat(encontrado.get().movimiento().getReversoDe()).isEqualTo(new MovimientoId(original));
        assertThat(adapter().tieneReverso(new MovimientoId(original))).isTrue();
    }

    @Test
    @SuppressWarnings("unchecked")
    void listaConFiltroParametrizadoYOrdenPermitido() {
        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(fila(null)), Pageable.ofSize(10), 1));

        Pagina<Movimiento> pagina = adapter()
                .listar(
                        new FiltroMovimientos(null, null, null, null),
                        new SolicitudPagina(0, 10, "inyeccion;--", false));

        assertThat(pagina.contenido()).hasSize(1);
        ArgumentCaptor<Pageable> paginas = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), paginas.capture());
        assertThat(paginas.getValue().getSort()).containsExactly(Sort.Order.desc("fecha"), Sort.Order.desc("id"));

        adapter().listar(new FiltroMovimientos(null, null, null, null), new SolicitudPagina(0, 10, "valor", true));
    }

    @Test
    @SuppressWarnings("unchecked")
    void laEspecificacionAgregaUnaCondicionPorCadaFiltroPresente() {
        Root<MovimientoEntity> root = mock(Root.class);
        Path<Object> cuenta = mock(Path.class);
        Path<Object> campo = mock(Path.class);
        Path<Instant> fecha = mock(Path.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Predicate condicion = mock(Predicate.class);
        when(root.get("cuenta")).thenReturn(cuenta);
        when(cuenta.get(any(String.class))).thenReturn(campo);
        when(root.<Instant>get("fecha")).thenReturn(fecha);
        when(cb.equal(eq(campo), any(Object.class))).thenReturn(condicion);
        when(cb.greaterThanOrEqualTo(eq(fecha), any(Instant.class))).thenReturn(condicion);
        when(cb.lessThan(eq(fecha), any(Instant.class))).thenReturn(condicion);
        FiltroMovimientos completo = new FiltroMovimientos(
                new NumeroCuenta("478758"), new ClienteId(TITULAR), AHORA, AHORA.plusSeconds(86_400));

        MovimientoPersistenceAdapter.especificacion(completo).toPredicate(root, query, cb);
        MovimientoPersistenceAdapter.especificacion(new FiltroMovimientos(null, null, null, null))
                .toPredicate(root, query, cb);

        ArgumentCaptor<Predicate[]> condiciones = ArgumentCaptor.forClass(Predicate[].class);
        verify(cb, org.mockito.Mockito.times(2)).and(condiciones.capture());
        assertThat(condiciones.getAllValues().get(0)).hasSize(4);
        assertThat(condiciones.getAllValues().get(1)).isEmpty();
        verify(cb).equal(campo, "478758");
        verify(cb).equal(campo, TITULAR);
    }
}
