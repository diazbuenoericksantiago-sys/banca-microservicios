package com.banca.cuenta.domain.exception;

/**
 * Raiz sellada de los errores de negocio del contexto de cuentas y movimientos.
 *
 * <p>Al ser {@code sealed}, la capa REST traduce cada error a un estado HTTP con un {@code switch} exhaustivo: si se
 * agrega un error nuevo y no se mapea, el codigo no compila.
 */
public abstract sealed class CuentaDomainException extends RuntimeException
        permits CuentaNoEncontradaException,
                MovimientoNoEncontradoException,
                ClienteNoEncontradoException,
                CuentaDuplicadaException,
                DatoInvalidoException,
                SaldoNoDisponibleException,
                CuentaInactivaException,
                ClienteNoDisponibleException,
                MovimientoYaRevertidoException,
                IdempotenciaConflictoException,
                VersionDesactualizadaException {

    private static final long serialVersionUID = 1L;

    private final String codigo;

    /**
     * Crea el error.
     *
     * @param codigo codigo estable para los consumidores de la API
     * @param mensaje mensaje legible, sin datos sensibles
     */
    protected CuentaDomainException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    /**
     * Codigo estable del error.
     *
     * @return codigo, por ejemplo {@code SALDO_NO_DISPONIBLE}
     */
    public String getCodigo() {
        return codigo;
    }
}
