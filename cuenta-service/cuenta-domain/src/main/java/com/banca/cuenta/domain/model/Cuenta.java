package com.banca.cuenta.domain.model;

import com.banca.cuenta.domain.exception.CuentaInactivaException;
import com.banca.cuenta.domain.exception.DatoInvalidoException;
import com.banca.cuenta.domain.exception.MovimientoNoEncontradoException;
import com.banca.cuenta.domain.exception.SaldoNoDisponibleException;
import com.banca.cuenta.domain.exception.VersionDesactualizadaException;
import java.time.Instant;
import java.util.Objects;

/**
 * Agregado raiz: una cuenta bancaria y su saldo.
 *
 * <p>Toda la regla financiera vive aqui (F2/F3): el saldo inicial no cambia nunca, el saldo disponible solo cambia
 * a traves de un movimiento y ningun movimiento puede dejarlo negativo. La capa de aplicacion obtiene la cuenta con
 * bloqueo pesimista, de modo que dos retiros simultaneos se serializan y no pueden sobregirarla.
 */
public final class Cuenta {

    private final NumeroCuenta numero;
    private TipoCuenta tipo;
    private final Dinero saldoInicial;
    private Dinero saldoDisponible;
    private boolean estado;
    private final ClienteId clienteId;
    private Auditoria auditoria;

    private Cuenta(
            NumeroCuenta numero,
            TipoCuenta tipo,
            Dinero saldoInicial,
            Dinero saldoDisponible,
            boolean estado,
            ClienteId clienteId,
            Auditoria auditoria) {
        this.numero = Objects.requireNonNull(numero, "numero");
        this.tipo = Objects.requireNonNull(tipo, "tipo");
        this.saldoInicial = Objects.requireNonNull(saldoInicial, "saldoInicial");
        this.saldoDisponible = Objects.requireNonNull(saldoDisponible, "saldoDisponible");
        this.estado = estado;
        this.clienteId = Objects.requireNonNull(clienteId, "clienteId");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
    }

    /**
     * Abre una cuenta nueva (Factory Method). El saldo disponible arranca igual al saldo inicial.
     *
     * @param numero numero de cuenta
     * @param tipo tipo de cuenta
     * @param saldoInicial saldo de apertura, no negativo
     * @param estado estado inicial
     * @param clienteId titular
     * @param ahora instante de apertura
     * @return cuenta nueva
     */
    public static Cuenta abrir(
            NumeroCuenta numero,
            TipoCuenta tipo,
            Dinero saldoInicial,
            boolean estado,
            ClienteId clienteId,
            Instant ahora) {
        if (saldoInicial.esNegativo()) {
            throw new DatoInvalidoException("saldoInicial", "no puede ser negativo");
        }
        return new Cuenta(numero, tipo, saldoInicial, saldoInicial, estado, clienteId, Auditoria.nueva(ahora));
    }

    /**
     * Reconstruye una cuenta desde su almacenamiento.
     *
     * @param numero numero de cuenta
     * @param tipo tipo de cuenta
     * @param saldos saldo inicial y disponible
     * @param estado estado
     * @param clienteId titular
     * @param auditoria datos de ciclo de vida
     * @return cuenta
     */
    public static Cuenta reconstituir(
            NumeroCuenta numero,
            TipoCuenta tipo,
            Saldos saldos,
            boolean estado,
            ClienteId clienteId,
            Auditoria auditoria) {
        return new Cuenta(numero, tipo, saldos.inicial(), saldos.disponible(), estado, clienteId, auditoria);
    }

    /**
     * Registra un movimiento (F2). Un valor positivo es un credito y uno negativo un debito.
     *
     * @param valor valor con signo, distinto de cero
     * @param descripcion descripcion opcional; por defecto "Retiro de 575" o "Deposito de 600"
     * @param ahora instante del movimiento
     * @return movimiento con el saldo resultante
     * @throws SaldoNoDisponibleException si el saldo quedaria negativo (F3)
     * @throws CuentaInactivaException si la cuenta esta inactiva
     */
    public Movimiento registrarMovimiento(Dinero valor, String descripcion, Instant ahora) {
        if (valor.esCero()) {
            throw new DatoInvalidoException("valor", "debe ser distinto de cero");
        }
        String texto = Descripcion.validar(descripcion);
        if (texto == null) {
            texto = TipoMovimiento.de(valor).etiqueta() + " de "
                    + valor.absoluto().legible();
        }
        return aplicar(valor, texto, null, ahora);
    }

    /**
     * Compensa un movimiento con otro de signo contrario. Tambien respeta la regla de saldo: revertir un deposito ya
     * gastado no puede dejar la cuenta en negativo.
     *
     * @param original movimiento a revertir, de esta misma cuenta
     * @param ahora instante del reverso
     * @return movimiento de reverso
     */
    public Movimiento revertir(Movimiento original, Instant ahora) {
        if (!original.getNumeroCuenta().equals(numero)) {
            throw new MovimientoNoEncontradoException();
        }
        if (original.esReverso()) {
            throw new DatoInvalidoException("movimientoId", "un reverso no se puede revertir");
        }
        return aplicar(
                original.getValor().negar(),
                "Reverso de " + original.getMovimientoId(),
                original.getMovimientoId(),
                ahora);
    }

    private Movimiento aplicar(Dinero valor, String descripcion, MovimientoId reversoDe, Instant ahora) {
        if (!estado) {
            throw new CuentaInactivaException();
        }
        Dinero resultante = saldoDisponible.sumar(valor);
        if (resultante.esNegativo()) {
            throw new SaldoNoDisponibleException();
        }
        saldoDisponible = resultante;
        auditoria = auditoria.tocar(ahora);
        return Movimiento.nuevo(numero, valor, resultante, descripcion, reversoDe, ahora);
    }

    /**
     * Cambia tipo y/o estado. Los valores nulos se conservan (PATCH). El saldo inicial es inmutable.
     *
     * @param nuevoTipo tipo nuevo, o {@code null}
     * @param nuevoEstado estado nuevo, o {@code null}
     * @param ahora instante del cambio
     */
    public void actualizar(TipoCuenta nuevoTipo, Boolean nuevoEstado, Instant ahora) {
        if (nuevoTipo != null) {
            tipo = nuevoTipo;
        }
        if (nuevoEstado != null) {
            estado = nuevoEstado;
        }
        auditoria = auditoria.tocar(ahora);
    }

    /**
     * Inactiva la cuenta (por ejemplo, porque el titular fue eliminado).
     *
     * @param ahora instante del cambio
     * @return {@code true} si estaba activa
     */
    public boolean inactivar(Instant ahora) {
        if (!estado) {
            return false;
        }
        estado = false;
        auditoria = auditoria.tocar(ahora);
        return true;
    }

    /**
     * Verifica la precondicion {@code If-Match}.
     *
     * @param versionEsperada version enviada por el cliente, o {@code null} si no envio precondicion
     */
    public void verificarVersion(Long versionEsperada) {
        if (versionEsperada != null && versionEsperada != auditoria.version()) {
            throw new VersionDesactualizadaException();
        }
    }

    /**
     * Indica si la cuenta pertenece al cliente.
     *
     * @param cliente cliente a comparar
     * @return {@code true} si es el titular
     */
    public boolean perteneceA(ClienteId cliente) {
        return clienteId.equals(cliente);
    }

    /**
     * Numero de cuenta.
     *
     * @return numero
     */
    public NumeroCuenta getNumero() {
        return numero;
    }

    /**
     * Tipo de cuenta.
     *
     * @return tipo
     */
    public TipoCuenta getTipo() {
        return tipo;
    }

    /**
     * Saldo de apertura, inmutable.
     *
     * @return saldo inicial
     */
    public Dinero getSaldoInicial() {
        return saldoInicial;
    }

    /**
     * Saldo actual.
     *
     * @return saldo disponible
     */
    public Dinero getSaldoDisponible() {
        return saldoDisponible;
    }

    /**
     * Estado de la cuenta.
     *
     * @return {@code true} si esta activa
     */
    public boolean isEstado() {
        return estado;
    }

    /**
     * Titular.
     *
     * @return identificador del cliente
     */
    public ClienteId getClienteId() {
        return clienteId;
    }

    /**
     * Datos de ciclo de vida.
     *
     * @return auditoria
     */
    public Auditoria getAuditoria() {
        return auditoria;
    }

    @Override
    public String toString() {
        return "Cuenta[numero=" + numero + ", tipo=" + tipo + ", estado=" + estado + "]";
    }

    /**
     * Saldos de una cuenta al reconstituirla.
     *
     * @param inicial saldo de apertura
     * @param disponible saldo actual
     */
    public record Saldos(Dinero inicial, Dinero disponible) {}
}
