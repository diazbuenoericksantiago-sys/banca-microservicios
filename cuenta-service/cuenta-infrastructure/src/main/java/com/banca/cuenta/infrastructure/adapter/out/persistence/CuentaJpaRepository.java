package com.banca.cuenta.infrastructure.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

/** Acceso a la tabla {@code cuenta}. Todas las consultas son estaticas y parametrizadas. */
public interface CuentaJpaRepository extends JpaRepository<CuentaEntity, Long> {

    /**
     * Busca por numero.
     *
     * @param numeroCuenta numero
     * @return cuenta
     */
    Optional<CuentaEntity> findByNumeroCuenta(String numeroCuenta);

    /**
     * Busca por numero con {@code SELECT ... FOR UPDATE}. Si otra transaccion tiene la fila, espera como maximo el
     * {@code lock_timeout} de la sesion y luego falla (sin esperas indefinidas).
     *
     * @param numeroCuenta numero
     * @return cuenta bloqueada
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT c FROM CuentaEntity c WHERE c.numeroCuenta = :numeroCuenta")
    Optional<CuentaEntity> bloquearPorNumero(@Param("numeroCuenta") String numeroCuenta);

    /**
     * Indica si el numero existe.
     *
     * @param numeroCuenta numero
     * @return {@code true} si existe
     */
    boolean existsByNumeroCuenta(String numeroCuenta);

    /**
     * Cuentas de un titular.
     *
     * @param clienteId titular
     * @param pageable pagina
     * @return pagina de cuentas
     */
    Page<CuentaEntity> findByClienteId(UUID clienteId, Pageable pageable);

    /**
     * Inactiva las cuentas activas de un titular.
     *
     * @param clienteId titular
     * @param ahora instante del cambio
     * @return filas afectadas
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CuentaEntity c SET c.estado = false, c.actualizadoEn = :ahora, c.version = c.version + 1 "
            + "WHERE c.clienteId = :clienteId AND c.estado = true")
    int inactivarDelCliente(@Param("clienteId") UUID clienteId, @Param("ahora") Instant ahora);

    /**
     * Estado de cuenta en una sola consulta (sin N+1): cada cuenta del cliente con sus movimientos del periodo. Las
     * cuentas sin movimientos aparecen una vez gracias al LEFT JOIN. Usa el indice {@code (cuenta_id, fecha)}.
     *
     * @param clienteId titular
     * @param desde instante inicial (inclusive)
     * @param hasta instante final (exclusivo)
     * @return filas ordenadas por cuenta y fecha
     */
    @Query("""
            SELECT new com.banca.cuenta.infrastructure.adapter.out.persistence.FilaReporteProyeccion(
                c.numeroCuenta, c.tipo, c.saldoInicial, c.saldoDisponible, c.estado,
                m.movimientoId, m.fecha, m.valor, m.saldo, m.descripcion)
            FROM CuentaEntity c
            LEFT JOIN MovimientoEntity m ON m.cuenta = c AND m.fecha >= :desde AND m.fecha < :hasta
            WHERE c.clienteId = :clienteId
            ORDER BY c.numeroCuenta, m.fecha, m.movimientoId
            """)
    List<FilaReporteProyeccion> estadoDeCuenta(
            @Param("clienteId") UUID clienteId, @Param("desde") Instant desde, @Param("hasta") Instant hasta);
}
