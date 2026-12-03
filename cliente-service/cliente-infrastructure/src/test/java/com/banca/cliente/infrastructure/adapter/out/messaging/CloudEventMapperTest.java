package com.banca.cliente.infrastructure.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.banca.cliente.domain.event.ClienteActualizado;
import com.banca.cliente.domain.event.ClienteCreado;
import com.banca.cliente.domain.event.ClienteEliminado;
import com.banca.cliente.domain.model.ClienteId;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CloudEventMapperTest {

    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    private final JsonMapper json = JsonMapper.builder().build();
    private final CloudEventMapper mapper = new CloudEventMapper(json);

    @Test
    void serializaUnCloudEventEstructuradoSinDatosSensibles() {
        UUID eventoId = UUID.randomUUID();
        ClienteId clienteId = ClienteId.nuevo();

        OutboxEventoEntity fila = mapper.aOutbox(new ClienteCreado(eventoId, clienteId, "Jose Lema", true, 0, AHORA));

        JsonNode evento = json.readTree(fila.getPayload());
        assertThat(fila.getId()).isEqualTo(eventoId);
        assertThat(fila.getAgregadoId()).isEqualTo(clienteId.valor());
        assertThat(fila.getTipo()).isEqualTo(CloudEventMapper.TIPO_CREADO);
        assertThat(fila.getCreadoEn()).isEqualTo(AHORA);
        assertThat(fila.getPublicadoEn()).isNull();
        assertThat(evento.get("specversion").asString()).isEqualTo("1.0");
        assertThat(evento.get("id").asString()).isEqualTo(eventoId.toString());
        assertThat(evento.get("source").asString()).isEqualTo(CloudEventMapper.SOURCE);
        assertThat(evento.get("subject").asString()).isEqualTo(clienteId.toString());
        assertThat(evento.get("time").asString()).isEqualTo("2022-02-10T15:00:00Z");
        JsonNode datos = evento.get("data");
        assertThat(datos.get("nombre").asString()).isEqualTo("Jose Lema");
        assertThat(datos.get("estado").asBoolean()).isTrue();
        assertThat(datos.get("eliminado").asBoolean()).isFalse();
        assertThat(datos.get("version").asLong()).isZero();
        assertThat(fila.getPayload()).doesNotContain("identificacion", "telefono", "direccion", "contrasena");
    }

    @Test
    void cadaEventoTieneSuTipoVersionado() {
        ClienteId id = ClienteId.nuevo();

        assertThat(CloudEventMapper.tipo(new ClienteActualizado(UUID.randomUUID(), id, "J", true, 1, AHORA)))
                .isEqualTo("com.banca.cliente.actualizado.v1");
        OutboxEventoEntity eliminado =
                mapper.aOutbox(new ClienteEliminado(UUID.randomUUID(), id, "Jose Lema", false, 2, AHORA));
        assertThat(eliminado.getTipo()).isEqualTo("com.banca.cliente.eliminado.v1");
        assertThat(json.readTree(eliminado.getPayload())
                        .get("data")
                        .get("eliminado")
                        .asBoolean())
                .isTrue();
    }
}
