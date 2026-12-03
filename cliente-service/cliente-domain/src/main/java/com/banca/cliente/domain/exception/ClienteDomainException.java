package com.banca.cliente.domain.exception;

/**
 * Raiz sellada de los errores de negocio del contexto de clientes.
 *
 * <p>Al ser {@code sealed}, la capa REST traduce cada error a un estado HTTP con un {@code switch} exhaustivo: si se
 * agrega un error nuevo y no se mapea, el codigo no compila.
 */
public abstract sealed class ClienteDomainException extends RuntimeException
        permits ClienteNoEncontradoException,
                IdentificacionDuplicadaException,
                DatoInvalidoException,
                CredencialesInvalidasException,
                OperacionNoPermitidaException,
                VersionDesactualizadaException {

    private static final long serialVersionUID = 1L;

    private final String codigo;

    /**
     * Crea el error.
     *
     * @param codigo codigo estable para los consumidores de la API
     * @param mensaje mensaje legible, sin datos sensibles
     */
    protected ClienteDomainException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    /**
     * Codigo estable del error.
     *
     * @return codigo, por ejemplo {@code CLIENTE_NO_ENCONTRADO}
     */
    public String getCodigo() {
        return codigo;
    }
}
