package com.banca.cliente.application.port.out;

import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.domain.model.Identificacion;
import java.util.Optional;

/** Persistencia de clientes. */
public interface ClienteRepositoryPort {

    /**
     * Guarda el cliente y sincroniza su version.
     *
     * @param cliente cliente nuevo o modificado
     * @return cliente tal como quedo almacenado
     */
    Cliente guardar(Cliente cliente);

    /**
     * Busca un cliente, incluidos los eliminados logicamente.
     *
     * @param clienteId identificador publico
     * @return cliente, si existe
     */
    Optional<Cliente> buscarPorId(ClienteId clienteId);

    /**
     * Busca un cliente por su identificacion.
     *
     * @param identificacion cedula o RUC
     * @return cliente, si existe
     */
    Optional<Cliente> buscarPorIdentificacion(Identificacion identificacion);

    /**
     * Indica si la identificacion ya esta registrada.
     *
     * @param identificacion cedula o RUC
     * @return {@code true} si existe
     */
    boolean existePorIdentificacion(Identificacion identificacion);

    /**
     * Lista los clientes no eliminados.
     *
     * @param solicitud pagina y orden solicitados (orden ya validado con lista blanca)
     * @return pagina de clientes
     */
    Pagina<Cliente> listar(SolicitudPagina solicitud);
}
