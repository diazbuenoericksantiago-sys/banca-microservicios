package com.banca.platform.masking;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Serializadores Jackson que enmascaran datos sensibles en las respuestas de la API.
 *
 * <p>Uso: {@code @JsonSerialize(using = SensibleSerializers.Identificacion.class)} sobre el campo del DTO.
 */
public final class SensibleSerializers {

    private SensibleSerializers() {}

    /** Identificacion: deja visibles los ultimos 4 caracteres. */
    public static final class Identificacion extends ValueSerializer<String> {
        @Override
        public void serialize(String value, JsonGenerator gen, SerializationContext ctxt) {
            gen.writeString(Enmascarador.ultimos(value, 4));
        }
    }

    /** Telefono: deja visibles los ultimos 3 digitos. */
    public static final class Telefono extends ValueSerializer<String> {
        @Override
        public void serialize(String value, JsonGenerator gen, SerializationContext ctxt) {
            gen.writeString(Enmascarador.ultimos(value, 3));
        }
    }
}
