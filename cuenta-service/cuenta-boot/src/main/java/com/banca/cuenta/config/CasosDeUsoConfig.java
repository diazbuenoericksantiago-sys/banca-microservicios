package com.banca.cuenta.config;

import com.banca.cuenta.application.port.out.ClienteSnapshotRepositoryPort;
import com.banca.cuenta.application.port.out.CuentaRepositoryPort;
import com.banca.cuenta.application.port.out.EventoProcesadoPort;
import com.banca.cuenta.application.port.out.IdempotenciaPort;
import com.banca.cuenta.application.port.out.MovimientoRepositoryPort;
import com.banca.cuenta.application.port.out.ReporteQueryPort;
import com.banca.cuenta.application.port.out.UnidadDeTrabajoPort;
import com.banca.cuenta.application.port.out.UsuarioActualPort;
import com.banca.cuenta.application.service.CuentaService;
import com.banca.cuenta.application.service.MovimientoService;
import com.banca.cuenta.application.service.ReporteService;
import com.banca.cuenta.application.service.SincronizacionClienteService;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Ensambla los casos de uso. La capa de aplicacion no conoce Spring: aqui se registran como beans y se les
 * inyectan los adaptadores que implementan sus puertos.
 */
@Configuration(proxyBeanMethods = false)
public class CasosDeUsoConfig {

    /**
     * Reloj del sistema en UTC; las pruebas lo reemplazan por uno fijo.
     *
     * @return reloj
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Casos de uso de cuentas (abrir, consultar y actualizar).
     *
     * @param cuentas repositorio de cuentas
     * @param clientes copia local de los clientes
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     * @param clock reloj
     * @return servicio de cuentas
     */
    @Bean
    public CuentaService cuentaService(
            CuentaRepositoryPort cuentas,
            ClienteSnapshotRepositoryPort clientes,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo,
            Clock clock) {
        return new CuentaService(cuentas, clientes, usuarioActual, unidadDeTrabajo, clock);
    }

    /**
     * Casos de uso de movimientos (registrar, consultar, actualizar descripcion y revertir).
     *
     * @param cuentas repositorio de cuentas
     * @param movimientos repositorio de movimientos
     * @param idempotencia registro de claves de idempotencia
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     * @param clock reloj
     * @return servicio de movimientos
     */
    @Bean
    public MovimientoService movimientoService(
            CuentaRepositoryPort cuentas,
            MovimientoRepositoryPort movimientos,
            IdempotenciaPort idempotencia,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo,
            Clock clock) {
        return new MovimientoService(
                new MovimientoService.Dependencias(cuentas, movimientos, idempotencia, usuarioActual, unidadDeTrabajo),
                clock);
    }

    /**
     * Reporte "Estado de cuenta".
     *
     * @param consultas consulta del reporte
     * @param clientes copia local de los clientes
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     * @param zonaBanco zona horaria del banco
     * @return servicio de reportes
     */
    @Bean
    public ReporteService reporteService(
            ReporteQueryPort consultas,
            ClienteSnapshotRepositoryPort clientes,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo,
            ZoneId zonaBanco) {
        return new ReporteService(consultas, clientes, usuarioActual, unidadDeTrabajo, zonaBanco);
    }

    /**
     * Sincronizacion de la copia local de clientes a partir de eventos.
     *
     * @param clientes copia local de los clientes
     * @param cuentas repositorio de cuentas
     * @param procesados registro de eventos procesados
     * @param unidadDeTrabajo limites transaccionales
     * @param clock reloj
     * @return servicio de sincronizacion
     */
    @Bean
    public SincronizacionClienteService sincronizacionClienteService(
            ClienteSnapshotRepositoryPort clientes,
            CuentaRepositoryPort cuentas,
            EventoProcesadoPort procesados,
            UnidadDeTrabajoPort unidadDeTrabajo,
            Clock clock) {
        return new SincronizacionClienteService(clientes, cuentas, procesados, unidadDeTrabajo, clock);
    }
}
