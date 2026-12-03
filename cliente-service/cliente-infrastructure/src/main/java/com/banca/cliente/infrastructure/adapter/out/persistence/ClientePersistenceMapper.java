package com.banca.cliente.infrastructure.adapter.out.persistence;

import com.banca.cliente.domain.model.Auditoria;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.domain.model.Credencial;
import com.banca.cliente.domain.model.DatosPersona;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.IntentosAcceso;
import com.banca.cliente.domain.model.Telefono;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Traduccion entre el agregado {@link Cliente} y su representacion JPA.
 *
 * <p>Hacia la base de datos se usa MapStruct sobre la entidad administrada (la llave interna y la version las
 * gestiona Hibernate). Desde la base de datos el agregado se reconstruye con su fabrica, que vuelve a validar
 * las invariantes.
 */
@Mapper
public interface ClientePersistenceMapper {

    /**
     * Copia el estado del agregado sobre la entidad.
     *
     * @param cliente agregado
     * @param entity entidad nueva o administrada
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "clienteId", source = "clienteId.valor")
    @Mapping(target = "identificacion", source = "identificacion.valor")
    @Mapping(target = "telefono", source = "telefono.valor")
    @Mapping(target = "contrasena", source = "credencial.hash")
    @Mapping(target = "intentosFallidos", source = "credencial.intentos.fallidos")
    @Mapping(target = "bloqueadoHasta", source = "credencial.intentos.bloqueadoHasta")
    @Mapping(target = "creadoEn", source = "auditoria.creadoEn")
    @Mapping(target = "actualizadoEn", source = "auditoria.actualizadoEn")
    @Mapping(target = "eliminadoEn", source = "auditoria.eliminadoEn")
    void copiar(Cliente cliente, @MappingTarget ClienteEntity entity);

    /**
     * Reconstruye el agregado desde la entidad.
     *
     * @param entity entidad
     * @return agregado
     */
    default Cliente aDominio(ClienteEntity entity) {
        DatosPersona datos = new DatosPersona(
                entity.getNombre(),
                entity.getGenero(),
                entity.getEdad(),
                new Identificacion(entity.getIdentificacion()),
                entity.getDireccion(),
                new Telefono(entity.getTelefono()));
        Credencial credencial = new Credencial(
                entity.getContrasena(), new IntentosAcceso(entity.getIntentosFallidos(), entity.getBloqueadoHasta()));
        Auditoria auditoria = new Auditoria(
                entity.getCreadoEn(), entity.getActualizadoEn(), entity.getEliminadoEn(), entity.getVersion());
        return Cliente.reconstituir(
                new ClienteId(entity.getClienteId()), datos, credencial, entity.isEstado(), auditoria);
    }
}
