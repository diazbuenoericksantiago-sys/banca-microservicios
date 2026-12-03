package com.banca.cuenta.infrastructure.adapter.out.persistence;

import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.out.CuentaRepositoryPort;
import com.banca.cuenta.domain.model.Auditoria;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** Adaptador de persistencia de cuentas. */
@Component
public class CuentaPersistenceAdapter implements CuentaRepositoryPort {

    /** Propiedades de orden permitidas (lista blanca) y su columna. */
    static final Map<String, String> ORDEN = Map.of("numeroCuenta", "numeroCuenta", "creadoEn", "creadoEn");

    private final CuentaJpaRepository repository;

    /**
     * Crea el adaptador.
     *
     * @param repository repositorio Spring Data
     */
    public CuentaPersistenceAdapter(CuentaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Cuenta guardar(Cuenta cuenta) {
        CuentaEntity entity =
                repository.findByNumeroCuenta(cuenta.getNumero().valor()).orElseGet(CuentaEntity::new);
        copiar(cuenta, entity);
        return aDominio(repository.saveAndFlush(entity));
    }

    @Override
    public Optional<Cuenta> buscar(NumeroCuenta numero) {
        return repository.findByNumeroCuenta(numero.valor()).map(CuentaPersistenceAdapter::aDominio);
    }

    @Override
    public Optional<Cuenta> bloquear(NumeroCuenta numero) {
        return repository.bloquearPorNumero(numero.valor()).map(CuentaPersistenceAdapter::aDominio);
    }

    @Override
    public boolean existe(NumeroCuenta numero) {
        return repository.existsByNumeroCuenta(numero.valor());
    }

    @Override
    public Pagina<Cuenta> listar(ClienteId titular, SolicitudPagina solicitud) {
        String propiedad = ORDEN.getOrDefault(solicitud.ordenarPor(), "numeroCuenta");
        Sort orden = Sort.by(solicitud.ascendente() ? Sort.Direction.ASC : Sort.Direction.DESC, propiedad)
                .and(Sort.by("id"));
        Pageable pageable = PageRequest.of(solicitud.numero(), solicitud.tamano(), orden);
        Page<CuentaEntity> pagina =
                titular == null ? repository.findAll(pageable) : repository.findByClienteId(titular.valor(), pageable);
        return new Pagina<>(
                pagina.map(CuentaPersistenceAdapter::aDominio).getContent(),
                solicitud.numero(),
                solicitud.tamano(),
                pagina.getTotalElements());
    }

    @Override
    public int inactivarDelCliente(ClienteId titular, Instant ahora) {
        return repository.inactivarDelCliente(titular.valor(), ahora);
    }

    static void copiar(Cuenta cuenta, CuentaEntity entity) {
        entity.setNumeroCuenta(cuenta.getNumero().valor());
        entity.setTipo(cuenta.getTipo());
        entity.setSaldoInicial(cuenta.getSaldoInicial().valor());
        entity.setSaldoDisponible(cuenta.getSaldoDisponible().valor());
        entity.setEstado(cuenta.isEstado());
        entity.setClienteId(cuenta.getClienteId().valor());
        entity.setCreadoEn(cuenta.getAuditoria().creadoEn());
        entity.setActualizadoEn(cuenta.getAuditoria().actualizadoEn());
    }

    static Cuenta aDominio(CuentaEntity entity) {
        return Cuenta.reconstituir(
                new NumeroCuenta(entity.getNumeroCuenta()),
                entity.getTipo(),
                new Cuenta.Saldos(new Dinero(entity.getSaldoInicial()), new Dinero(entity.getSaldoDisponible())),
                entity.isEstado(),
                new ClienteId(entity.getClienteId()),
                new Auditoria(
                        entity.getCreadoEn(),
                        entity.getActualizadoEn(),
                        entity.getVersion() == null ? 0 : entity.getVersion()));
    }
}
