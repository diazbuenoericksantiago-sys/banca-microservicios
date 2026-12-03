package com.banca.cliente.application.port.in;

import com.banca.cliente.application.model.ClienteResultado;
import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.domain.model.ClienteId;

/** Consultas de clientes, con control de propiedad. */
public interface ConsultarClienteUseCase {

    /**
     * Obtiene un cliente. Un cliente solo puede consultarse a si mismo; si pide otro, recibe "no encontrado".
     *
     * @param clienteId identificador publico
     * @return cliente
     */
    ClienteResultado obtener(ClienteId clienteId);

    /**
     * Obtiene el cliente autenticado.
     *
     * @return cliente
     */
    ClienteResultado obtenerPropio();

    /**
     * Lista los clientes activos e inactivos no eliminados (solo operadores).
     *
     * @param solicitud pagina solicitada
     * @return pagina de clientes
     */
    Pagina<ClienteResultado> listar(SolicitudPagina solicitud);
}
