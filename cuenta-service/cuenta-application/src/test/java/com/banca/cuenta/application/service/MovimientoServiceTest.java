package com.banca.cuenta.application.service;

import static com.banca.cuenta.application.service.Soporte.JOSE;
import static com.banca.cuenta.application.service.Soporte.MARIANELA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cuenta.application.command.RegistrarMovimientoCommand;
import com.banca.cuenta.application.model.FiltroMovimientos;
import com.banca.cuenta.application.model.MovimientoRegistrado;
import com.banca.cuenta.application.model.MovimientoResultado;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.domain.exception.CuentaNoEncontradaException;
import com.banca.cuenta.domain.exception.IdempotenciaConflictoException;
import com.banca.cuenta.domain.exception.MovimientoNoEncontradoException;
import com.banca.cuenta.domain.exception.MovimientoYaRevertidoException;
import com.banca.cuenta.domain.exception.SaldoNoDisponibleException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Cuenta;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MovimientoServiceTest {

    private static final SolicitudPagina PAGINA = new SolicitudPagina(0, 20, "fecha", false);
    private static final NumeroCuenta CUENTA_JOSE = new NumeroCuenta("478758");
    private static final NumeroCuenta CUENTA_MARIANELA = new NumeroCuenta("225487");

    private final Soporte.CuentasEnMemoria cuentas = new Soporte.CuentasEnMemoria();
    private final Soporte.MovimientosEnMemoria movimientos = new Soporte.MovimientosEnMemoria(cuentas);
    private final Soporte.IdempotenciaEnMemoria idempotencia = new Soporte.IdempotenciaEnMemoria();
    private final Soporte.UsuarioFalso usuario = new Soporte.UsuarioFalso();
    private final MovimientoService servicio = new MovimientoService(
            new MovimientoService.Dependencias(
                    cuentas, movimientos, idempotencia, usuario, new Soporte.UnidadDeTrabajoDirecta()),
            Soporte.RELOJ);

    @BeforeEach
    void cuentas() {
        cuentas.guardar(cuenta(CUENTA_JOSE, "2000", JOSE));
        cuentas.guardar(cuenta(CUENTA_MARIANELA, "100", MARIANELA));
    }

    private static Cuenta cuenta(NumeroCuenta numero, String saldo, ClienteId titular) {
        return Cuenta.abrir(numero, TipoCuenta.AHORROS, Dinero.de(saldo), true, titular, Soporte.AHORA);
    }

    private static RegistrarMovimientoCommand movimiento(NumeroCuenta numero, String valor) {
        return new RegistrarMovimientoCommand(numero, Dinero.de(valor), null);
    }

    private Dinero saldo(NumeroCuenta numero) {
        return cuentas.datos.get(numero).getSaldoDisponible();
    }

    @Test
    @DisplayName("F2: registra el movimiento, actualiza el saldo y guarda la clave de idempotencia")
    void registraMovimiento() {
        MovimientoRegistrado registrado = servicio.registrar(movimiento(CUENTA_JOSE, "-575"), UUID.randomUUID());

        assertThat(registrado.repetido()).isFalse();
        assertThat(registrado.movimiento().tipo()).isEqualTo(TipoMovimiento.RETIRO);
        assertThat(registrado.movimiento().saldo()).isEqualTo(Dinero.de("1425"));
        assertThat(saldo(CUENTA_JOSE)).isEqualTo(Dinero.de("1425"));
        assertThat(cuentas.bloqueos).isEqualTo(1);
        assertThat(idempotencia.datos).hasSize(1);
    }

    @Test
    @DisplayName("un reintento con la misma clave devuelve el movimiento original sin aplicarlo dos veces")
    void reintentoIdempotente() {
        UUID clave = UUID.randomUUID();
        MovimientoRegistrado primero = servicio.registrar(movimiento(CUENTA_JOSE, "-575"), clave);

        MovimientoRegistrado segundo = servicio.registrar(movimiento(CUENTA_JOSE, "-575"), clave);

        assertThat(segundo.repetido()).isTrue();
        assertThat(segundo.movimiento().movimientoId())
                .isEqualTo(primero.movimiento().movimientoId());
        assertThat(saldo(CUENTA_JOSE)).isEqualTo(Dinero.de("1425"));
        assertThat(movimientos.datos).hasSize(1);
    }

    @Test
    @DisplayName("la misma clave con otro contenido se rechaza")
    void claveReutilizada() {
        UUID clave = UUID.randomUUID();
        servicio.registrar(movimiento(CUENTA_JOSE, "-575"), clave);

        assertThatThrownBy(() -> servicio.registrar(movimiento(CUENTA_JOSE, "-500"), clave))
                .isInstanceOf(IdempotenciaConflictoException.class);
        assertThat(saldo(CUENTA_JOSE)).isEqualTo(Dinero.de("1425"));
    }

    @Test
    @DisplayName("F3: sin saldo no se guarda nada")
    void saldoNoDisponible() {
        assertThatThrownBy(() -> servicio.registrar(movimiento(CUENTA_MARIANELA, "-100.01"), UUID.randomUUID()))
                .isInstanceOf(SaldoNoDisponibleException.class)
                .hasMessage("Saldo no disponible");
        assertThat(movimientos.datos).isEmpty();
        assertThat(idempotencia.datos).isEmpty();
        assertThat(saldo(CUENTA_MARIANELA)).isEqualTo(Dinero.de("100"));
    }

    @Test
    @DisplayName("un cliente opera sus cuentas y las ajenas no existen para el (IDOR)")
    void propiedadDeLaCuenta() {
        usuario.comoCliente(JOSE);

        assertThat(servicio.registrar(movimiento(CUENTA_JOSE, "100"), UUID.randomUUID())
                        .movimiento()
                        .saldo())
                .isEqualTo(Dinero.de("2100"));
        assertThatThrownBy(() -> servicio.registrar(movimiento(CUENTA_MARIANELA, "-1"), UUID.randomUUID()))
                .isInstanceOf(CuentaNoEncontradaException.class);
        assertThatThrownBy(() -> servicio.registrar(movimiento(new NumeroCuenta("000000"), "1"), UUID.randomUUID()))
                .isInstanceOf(CuentaNoEncontradaException.class);
        assertThatThrownBy(() -> servicio.registrar(movimiento(CUENTA_JOSE, "1"), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void consultaRespetandoLaPropiedad() {
        usuario.admin = true;
        MovimientoResultado deMarianela = servicio.registrar(movimiento(CUENTA_MARIANELA, "600"), UUID.randomUUID())
                .movimiento();
        MovimientoResultado deJose = servicio.registrar(movimiento(CUENTA_JOSE, "-575"), UUID.randomUUID())
                .movimiento();
        usuario.comoCliente(JOSE);

        assertThat(servicio.obtener(deJose.movimientoId()).valor()).isEqualTo(Dinero.de("-575"));
        assertThatThrownBy(() -> servicio.obtener(deMarianela.movimientoId()))
                .isInstanceOf(MovimientoNoEncontradoException.class);
        assertThat(servicio.listar(new FiltroMovimientos(null, MARIANELA, null, null), PAGINA)
                        .contenido())
                .extracting(MovimientoResultado::movimientoId)
                .containsExactly(deJose.movimientoId());
        assertThatThrownBy(() -> servicio.listar(new FiltroMovimientos(CUENTA_MARIANELA, null, null, null), PAGINA))
                .isInstanceOf(CuentaNoEncontradaException.class);
        assertThat(servicio.listar(new FiltroMovimientos(CUENTA_JOSE, null, null, null), PAGINA)
                        .totalElementos())
                .isEqualTo(1);

        usuario.sujeto = "sin-identidad";
        assertThat(servicio.listar(new FiltroMovimientos(null, null, null, null), PAGINA)
                        .contenido())
                .isEmpty();
    }

    @Test
    void elAdministradorListaTodosLosMovimientos() {
        servicio.registrar(movimiento(CUENTA_MARIANELA, "600"), UUID.randomUUID());
        servicio.registrar(movimiento(CUENTA_JOSE, "-575"), UUID.randomUUID());

        assertThat(servicio.listar(new FiltroMovimientos(null, null, null, null), PAGINA)
                        .totalElementos())
                .isEqualTo(2);
    }

    @Test
    void soloSeEditaLaDescripcion() {
        MovimientoResultado original = servicio.registrar(movimiento(CUENTA_JOSE, "-575"), UUID.randomUUID())
                .movimiento();

        MovimientoResultado editado = servicio.actualizarDescripcion(original.movimientoId(), "Retiro en cajero");

        assertThat(editado.descripcion()).isEqualTo("Retiro en cajero");
        assertThat(editado.valor()).isEqualTo(original.valor());
        assertThatThrownBy(() -> servicio.actualizarDescripcion(MovimientoId.nuevo(), "x"))
                .isInstanceOf(MovimientoNoEncontradoException.class);
    }

    @Test
    @DisplayName("un movimiento se corrige con un unico reverso")
    void reverso() {
        MovimientoResultado retiro = servicio.registrar(movimiento(CUENTA_JOSE, "-575"), UUID.randomUUID())
                .movimiento();

        MovimientoResultado reverso = servicio.revertir(retiro.movimientoId());

        assertThat(reverso.valor()).isEqualTo(Dinero.de("575"));
        assertThat(reverso.reversoDe()).isEqualTo(retiro.movimientoId());
        assertThat(saldo(CUENTA_JOSE)).isEqualTo(Dinero.de("2000"));
        assertThatThrownBy(() -> servicio.revertir(retiro.movimientoId()))
                .isInstanceOf(MovimientoYaRevertidoException.class);
        assertThatThrownBy(() -> servicio.revertir(MovimientoId.nuevo()))
                .isInstanceOf(MovimientoNoEncontradoException.class);
    }
}
