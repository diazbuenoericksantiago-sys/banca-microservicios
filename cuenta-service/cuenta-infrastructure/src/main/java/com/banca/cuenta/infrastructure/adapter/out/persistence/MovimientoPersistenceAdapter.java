package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.out.MovimientoRepositoryPort;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.Movimiento;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

/** Adaptador de persistencia de movimientos. */
@Component
public class MovimientoPersistenceAdapter implements MovimientoRepositoryPort {

    /** Propiedades de orden permitidas (lista blanca) y su columna. */
    static final Map<String, String> ORDEN = Map.of("fecha", "fecha", "valor", "valor");

    private static final String CUENTA = "cuenta";

    private final MovimientoJpaRepository repository;
    private final CuentaJpaRepository cuentas;

    /**
     * Crea el adaptador.
     *
     * @param repository repositorio de movimientos
     * @param cuentas repositorio de cuentas
     */
    public MovimientoPersistenceAdapter(MovimientoJpaRepository repository, CuentaJpaRepository cuentas) {
        this.repository = repository;
        this.cuentas = cuentas;
    }

    @Override
    public Movimiento guardar(Movimiento movimiento) {
        MovimientoEntity entity = repository
                .findByMovimientoId(movimiento.getMovimientoId().valor())
                .orElseGet(() -> nuevo(movimiento));
        entity.setDescripcion(movimiento.getDescripcion());
        return aDominio(repository.saveAndFlush(entity));
    }

    private MovimientoEntity nuevo(Movimiento movimiento) {
        MovimientoEntity entity = new MovimientoEntity();
        entity.setMovimientoId(movimiento.getMovimientoId().valor());
        entity.setCuenta(cuentas.findByNumeroCuenta(movimiento.getNumeroCuenta().valor())
                .orElseThrow(() -> new IllegalStateException("La cuenta del movimiento no existe")));
        entity.setFecha(movimiento.getFecha());
        entity.setTipo(movimiento.getTipo());
        entity.setValor(movimiento.getValor().valor());
        entity.setSaldo(movimiento.getSaldo().valor());
        entity.setReversoDe(
                movimiento.getReversoDe() == null
                        ? null
                        : movimiento.getReversoDe().valor());
        return entity;
    }

    @Override
    public Optional<MovimientoConTitular> buscar(MovimientoId movimientoId) {
        return repository
                .findByMovimientoId(movimientoId.valor())
                .map(entity -> new MovimientoConTitular(
                        aDominio(entity), new ClienteId(entity.getCuenta().getClienteId())));
    }

    @Override
    public boolean tieneReverso(MovimientoId movimientoId) {
        return repository.existsByReversoDe(movimientoId.valor());
    }

    @Override
    public Pagina<Movimiento> listar(FiltroMovimientos filtro, SolicitudPagina solicitud) {
        String propiedad = ORDEN.getOrDefault(solicitud.ordenarPor(), "fecha");
        Sort orden = Sort.by(solicitud.ascendente() ? Sort.Direction.ASC : Sort.Direction.DESC, propiedad)
                .and(Sort.by(Sort.Direction.DESC, "id"));
        Page<MovimientoEntity> pagina = repository.findAll(
                especificacion(filtro), PageRequest.of(solicitud.numero(), solicitud.tamano(), orden));
        return new Pagina<>(
                pagina.map(MovimientoPersistenceAdapter::aDominio).getContent(),
                solicitud.numero(),
                solicitud.tamano(),
                pagina.getTotalElements());
    }

    /** Filtros con Criteria API: cada valor viaja como parametro enlazado, nunca concatenado al SQL. */
    static Specification<MovimientoEntity> especificacion(FiltroMovimientos filtro) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            if (filtro.numeroCuenta() != null) {
                condiciones.add(cb.equal(
                        root.get(CUENTA).get("numeroCuenta"),
                        filtro.numeroCuenta().valor()));
            }
            if (filtro.clienteId() != null) {
                condiciones.add(cb.equal(
                        root.get(CUENTA).get("clienteId"), filtro.clienteId().valor()));
            }
            if (filtro.desde() != null) {
                condiciones.add(cb.greaterThanOrEqualTo(root.get("fecha"), filtro.desde()));
            }
            if (filtro.hasta() != null) {
                condiciones.add(cb.lessThan(root.get("fecha"), filtro.hasta()));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
    }

    static Movimiento aDominio(MovimientoEntity entity) {
        return Movimiento.reconstituir(
                new MovimientoId(entity.getMovimientoId()),
                new NumeroCuenta(entity.getCuenta().getNumeroCuenta()),
                entity.getFecha(),
                new Dinero(entity.getValor()),
                new Dinero(entity.getSaldo()),
                entity.getDescripcion(),
                entity.getReversoDe() == null ? null : new MovimientoId(entity.getReversoDe()));
    }
}
