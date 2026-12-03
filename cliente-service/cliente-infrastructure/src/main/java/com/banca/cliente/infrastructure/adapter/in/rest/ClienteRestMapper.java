package com.banca.cliente.infrastructure.adapter.in.rest;

import com.banca.cliente.application.command.ActualizarClienteCommand;
import com.banca.cliente.application.command.CrearClienteCommand;
import com.banca.cliente.application.model.ClienteResultado;
import com.banca.cliente.domain.model.DatosPersona;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.Telefono;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteCrearRequest;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteModificarRequest;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteReemplazarRequest;
import com.banca.cliente.infrastructure.adapter.in.rest.dto.ClienteResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Traduccion entre los DTO de la API y los comandos/resultados de la capa de aplicacion. */
@Mapper
public interface ClienteRestMapper {

    /**
     * Convierte el alta en comando. Los value objects del dominio validan nuevamente los datos.
     *
     * @param request peticion validada
     * @return comando
     */
    @Mapping(target = "persona", source = ".")
    @Mapping(target = "estado", source = "estado", defaultValue = "true")
    CrearClienteCommand aComando(ClienteCrearRequest request);

    /**
     * Datos personales del alta.
     *
     * @param request peticion validada
     * @return datos personales
     */
    DatosPersona aDatosPersona(ClienteCrearRequest request);

    /**
     * Convierte el reemplazo completo en comando.
     *
     * @param request peticion validada
     * @return comando
     */
    ActualizarClienteCommand aComando(ClienteReemplazarRequest request);

    /**
     * Convierte la modificacion parcial en comando.
     *
     * @param request peticion validada
     * @return comando
     */
    ActualizarClienteCommand aComando(ClienteModificarRequest request);

    /**
     * Convierte el resultado en la respuesta de la API.
     *
     * @param resultado cliente
     * @return respuesta
     */
    @Mapping(target = "clienteId", source = "clienteId.valor")
    @Mapping(target = "nombre", source = "persona.nombre")
    @Mapping(target = "genero", source = "persona.genero")
    @Mapping(target = "edad", source = "persona.edad")
    @Mapping(target = "identificacion", source = "persona.identificacion.valor")
    @Mapping(target = "direccion", source = "persona.direccion")
    @Mapping(target = "telefono", source = "persona.telefono.valor")
    ClienteResponse aRespuesta(ClienteResultado resultado);

    /**
     * Identificacion desde texto.
     *
     * @param valor texto validado
     * @return value object, o {@code null}
     */
    default Identificacion identificacion(String valor) {
        return valor == null ? null : new Identificacion(valor);
    }

    /**
     * Telefono desde texto.
     *
     * @param valor texto validado
     * @return value object, o {@code null}
     */
    default Telefono telefono(String valor) {
        return valor == null ? null : new Telefono(valor);
    }
}
