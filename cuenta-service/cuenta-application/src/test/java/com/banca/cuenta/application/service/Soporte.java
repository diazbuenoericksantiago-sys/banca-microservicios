package com.banca.cuenta.application.service;

import com.banca.cuenta.application.model.FilaReporte;
import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.RegistroIdempotencia;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.application.port.out.ClienteSnapshotRepositoryPort;
import com.banca.cuenta.application.port.out.CuentaRepositoryPort;
import com.banca.cuenta.application.port.out.EventoProcesadoPort;
import com.banca.cuenta.application.port.out.IdempotenciaPort;
import com.banca.cuenta.application.port.out.MovimientoRepositoryPort;
import com.banca.cuenta.application.port.out.ReporteQueryPort;
import com.banca.cuenta.application.port.out.UnidadDeTrabajoPort;
import com.banca.cuenta.application.port.out.UsuarioActualPort;
import com.banca.cuenta.domain.model.Auditoria;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.ClienteSnapshot;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Movimiento;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Dobles en memoria de los puertos de salida. */
final class Soporte {

    static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);
    static final ClienteId JOSE = new ClienteId(UUID.fromString("11111111-1111-4111-8111-111111111111"));
    static final ClienteId MARIANELA = new ClienteId(UUID.fromString("22222222-2222-4222-8222-222222222222"));

    private Soporte() {}

    static final class UnidadDeTrabajoDirecta implements UnidadDeTrabajoPort {
        int escrituras;
        int lecturas;

        @Override
        public <T> T enTransaccion(Supplier<T> trabajo) {
            escrituras++;
            return trabajo.get();
        }

        @Override
        public <T> T soloLectura(Supplier<T> trabajo) {
            lecturas++;
            return trabajo.get();
        }
    }

    static final class UsuarioFalso implements UsuarioActualPort {
        String sujeto = "operador-1";
        boolean admin = true;

        void comoCliente(ClienteId cliente) {
            sujeto = cliente.toString();
            admin = false;
        }

        @Override
        public String sujeto() {
            return sujeto;
        }

        @Override
        public boolean esAdmin() {
            return admin;
        }
    }

    static final class CuentasEnMemoria implements CuentaRepositoryPort {
        final Map<NumeroCuenta, Cuenta> datos = new LinkedHashMap<>();
        int bloqueos;

        @Override
        public Cuenta guardar(Cuenta cuenta) {
            long version = datos.containsKey(cuenta.getNumero())
                    ? cuenta.getAuditoria().version() + 1
                    : 0;
            Auditoria auditoria = cuenta.getAuditoria();
            Cuenta copia = Cuenta.reconstituir(
                    cuenta.getNumero(),
                    cuenta.getTipo(),
                    new Cuenta.Saldos(cuenta.getSaldoInicial(), cuenta.getSaldoDisponible()),
                    cuenta.isEstado(),
                    cuenta.getClienteId(),
                    new Auditoria(auditoria.creadoEn(), auditoria.actualizadoEn(), version));
            datos.put(cuenta.getNumero(), copia);
            return copia;
        }

        @Override
        public Optional<Cuenta> buscar(NumeroCuenta numero) {
            return Optional.ofNullable(datos.get(numero));
        }

        @Override
        public Optional<Cuenta> bloquear(NumeroCuenta numero) {
            bloqueos++;
            return buscar(numero);
        }

        @Override
        public boolean existe(NumeroCuenta numero) {
            return datos.containsKey(numero);
        }

        @Override
        public Pagina<Cuenta> listar(ClienteId titular, SolicitudPagina solicitud) {
            List<Cuenta> filtradas = datos.values().stream()
                    .filter(c -> titular == null || c.perteneceA(titular))
                    .toList();
            return new Pagina<>(filtradas, solicitud.numero(), solicitud.tamano(), filtradas.size());
        }

        @Override
        public int inactivarDelCliente(ClienteId titular, Instant ahora) {
            int total = 0;
            for (Cuenta cuenta : datos.values()) {
                if (cuenta.perteneceA(titular) && cuenta.inactivar(ahora)) {
                    total++;
                }
            }
            return total;
        }
    }

    static final class MovimientosEnMemoria implements MovimientoRepositoryPort {
        final Map<MovimientoId, Movimiento> datos = new LinkedHashMap<>();
        private final CuentasEnMemoria cuentas;

        MovimientosEnMemoria(CuentasEnMemoria cuentas) {
            this.cuentas = cuentas;
        }

        @Override
        public Movimiento guardar(Movimiento movimiento) {
            datos.put(movimiento.getMovimientoId(), movimiento);
            return movimiento;
        }

        @Override
        public Optional<MovimientoConTitular> buscar(MovimientoId movimientoId) {
            return Optional.ofNullable(datos.get(movimientoId)).map(m -> new MovimientoConTitular(m, titularDe(m)));
        }

        private ClienteId titularDe(Movimiento movimiento) {
            return cuentas.datos.get(movimiento.getNumeroCuenta()).getClienteId();
        }

        @Override
        public boolean tieneReverso(MovimientoId movimientoId) {
            return datos.values().stream().anyMatch(m -> movimientoId.equals(m.getReversoDe()));
        }

        @Override
        public Pagina<Movimiento> listar(FiltroMovimientos filtro, SolicitudPagina solicitud) {
            List<Movimiento> filtrados = datos.values().stream()
                    .filter(m ->
                            filtro.numeroCuenta() == null || m.getNumeroCuenta().equals(filtro.numeroCuenta()))
                    .filter(m -> filtro.clienteId() == null || titularDe(m).equals(filtro.clienteId()))
                    .filter(m -> filtro.desde() == null || !m.getFecha().isBefore(filtro.desde()))
                    .filter(m -> filtro.hasta() == null || m.getFecha().isBefore(filtro.hasta()))
                    .toList();
            return new Pagina<>(filtrados, solicitud.numero(), solicitud.tamano(), filtrados.size());
        }
    }

    static final class SnapshotsEnMemoria implements ClienteSnapshotRepositoryPort {
        final Map<ClienteId, ClienteSnapshot> datos = new HashMap<>();

        @Override
        public Optional<ClienteSnapshot> buscar(ClienteId clienteId) {
            return Optional.ofNullable(datos.get(clienteId));
        }

        @Override
        public void guardar(ClienteSnapshot snapshot) {
            datos.put(snapshot.clienteId(), snapshot);
        }
    }

    static final class IdempotenciaEnMemoria implements IdempotenciaPort {
        final Map<String, RegistroIdempotencia> datos = new HashMap<>();

        @Override
        public Optional<RegistroIdempotencia> buscar(String sujeto, UUID clave) {
            return Optional.ofNullable(datos.get(sujeto + "/" + clave));
        }

        @Override
        public void guardar(RegistroIdempotencia registro) {
            datos.put(registro.sujeto() + "/" + registro.clave(), registro);
        }
    }

    static final class ProcesadosEnMemoria implements EventoProcesadoPort {
        final Set<UUID> datos = new HashSet<>();

        @Override
        public boolean registrar(UUID eventoId, Instant ahora) {
            return datos.add(eventoId);
        }
    }

    /** Arma las filas del reporte a partir de los repositorios en memoria, como lo haria el JOIN real. */
    static final class ReporteEnMemoria implements ReporteQueryPort {
        private final CuentasEnMemoria cuentas;
        private final MovimientosEnMemoria movimientos;
        Instant desde;
        Instant hasta;

        ReporteEnMemoria(CuentasEnMemoria cuentas, MovimientosEnMemoria movimientos) {
            this.cuentas = cuentas;
            this.movimientos = movimientos;
        }

        @Override
        public List<FilaReporte> estadoDeCuenta(ClienteId clienteId, Instant desde, Instant hasta) {
            this.desde = desde;
            this.hasta = hasta;
            List<FilaReporte> filas = new ArrayList<>();
            cuentas.datos.values().stream()
                    .filter(c -> c.perteneceA(clienteId))
                    .sorted(Comparator.comparing(c -> c.getNumero().valor()))
                    .forEach(cuenta -> {
                        List<Movimiento> delPeriodo = movimientos.datos.values().stream()
                                .filter(m -> m.getNumeroCuenta().equals(cuenta.getNumero()))
                                .filter(m -> !m.getFecha().isBefore(desde)
                                        && m.getFecha().isBefore(hasta))
                                .toList();
                        if (delPeriodo.isEmpty()) {
                            filas.add(fila(cuenta, null));
                        }
                        delPeriodo.forEach(m -> filas.add(fila(
                                cuenta,
                                new FilaReporte.Detalle(
                                        m.getMovimientoId(),
                                        m.getFecha(),
                                        m.getValor(),
                                        m.getSaldo(),
                                        m.getDescripcion()))));
                    });
            return filas;
        }

        private static FilaReporte fila(Cuenta cuenta, FilaReporte.Detalle detalle) {
            return new FilaReporte(
                    cuenta.getNumero(),
                    cuenta.getTipo(),
                    cuenta.getSaldoInicial(),
                    cuenta.getSaldoDisponible(),
                    cuenta.isEstado(),
                    detalle);
        }
    }
}
