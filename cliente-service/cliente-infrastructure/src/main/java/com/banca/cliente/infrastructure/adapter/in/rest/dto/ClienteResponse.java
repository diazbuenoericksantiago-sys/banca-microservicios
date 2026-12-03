package com.banca.cliente.infrastructure.adapter.in.rest.dto;

import com.banca.cliente.domain.model.Genero;
import com.banca.platform.masking.SensibleSerializers;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * Cliente devuelto por la API. Identificacion y telefono se enmascaran; la contrasena nunca se expone.
 *
 * @param clienteId identificador publico
 * @param nombre nombre
 * @param genero genero
 * @param edad edad
 * @param identificacion identificacion enmascarada
 * @param direccion direccion
 * @param telefono telefono enmascarado
 * @param estado estado
 */
@Schema(description = "Cliente")
public record ClienteResponse(
        @Schema(example = "6f1c2a9e-4b7d-4c1e-9a1f-3e2d1c0b9a87")
        String clienteId,

        @Schema(example = "Jose Lema") String nombre,
        Genero genero,
        int edad,

        @Schema(example = "******0001") @JsonSerialize(using = SensibleSerializers.Identificacion.class)
        String identificacion,

        @Schema(example = "Otavalo sn y principal") String direccion,

        @Schema(example = "******785") @JsonSerialize(using = SensibleSerializers.Telefono.class)
        String telefono,

        boolean estado) {}
