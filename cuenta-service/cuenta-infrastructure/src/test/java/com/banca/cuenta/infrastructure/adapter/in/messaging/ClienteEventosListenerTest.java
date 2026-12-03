package com.banca.cuenta.infrastructure.adapter.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.banca.cuenta.application.model.EventoCliente;
import com.banca.cuenta.application.port.in.SincronizarClienteUseCase;
import com.banca.cuenta.domain.model.ClienteId;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ClienteEventosListenerTest {

    private static final String EVENTO_ID = "8a6e0804-2bd0-4672-b79d-d97027f9071a";
    private static final String CLIENTE_ID = "6f1c2a9e-4b7d-4c1e-9a1f-3e2d1c0b9a87";

    @Mock
    private SincronizarClienteUseCase sincronizar;

    private ClienteEventosListener listener() {
        return new ClienteEventosListener(sincronizar, JsonMapper.builder().build());
    }

    private static String evento(String tipo, String data) {
        return """
                {"specversion":"1.0","id":"%s","type":"%s","source":"/cliente-service",
                 "subject":"%s","data":%s}
                """.formatted(EVENTO_ID, tipo, CLIENTE_ID, data);
    }

    private static String datos(boolean eliminado) {
        return """
                {"clienteId":"%s","nombre":"Jose Lema","estado":true,"eliminado":%s,"version":2}
                """.formatted(CLIENTE_ID, eliminado);
    }

    private static ConsumerRecord<String, String> registro(String valor) {
        return new ConsumerRecord<>("clientes.v1.eventos", 0, 7L, CLIENTE_ID, valor);
    }

    @Test
    void aplicaUnEventoDeClienteValido() {
        when(sincronizar.aplicar(any())).thenReturn(true, false);

        listener().recibir(registro(evento("com.banca.cliente.eliminado.v1", datos(true))));
        listener().recibir(registro(evento("com.banca.cliente.eliminado.v1", datos(true))));

        ArgumentCaptor<EventoCliente> evento = ArgumentCaptor.forClass(EventoCliente.class);
        verify(sincronizar, org.mockito.Mockito.times(2)).aplicar(evento.capture());
        assertThat(evento.getValue())
                .isEqualTo(new EventoCliente(
                        UUID.fromString(EVENTO_ID), ClienteId.de(CLIENTE_ID), "Jose Lema", true, true, 2));
    }

    @Test
    void ignoraTiposDeEventoQueNoConoce() {
        listener().recibir(registro(evento("com.banca.cliente.contrasena-cambiada.v1", "{}")));

        verifyNoInteractions(sincronizar);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(
            strings = {
                "no es json",
                "{\"specversion\":\"0.3\"}",
                "{\"specversion\":1.0}",
                "{\"specversion\":null}",
                "{\"specversion\":\"1.0\",\"id\":\"x\",\"type\":\"com.banca.cliente.creado.v1\"}",
                "{\"specversion\":\"1.0\",\"id\":\"no-uuid\",\"type\":\"com.banca.cliente.creado.v1\",\"data\":{}}",
                "{\"specversion\":\"1.0\",\"id\":\"8a6e0804-2bd0-4672-b79d-d97027f9071a\","
                        + "\"type\":\"com.banca.cliente.creado.v1\",\"data\":{\"clienteId\":\"1 OR 1=1\"}}",
                "{\"specversion\":\"1.0\",\"id\":\"8a6e0804-2bd0-4672-b79d-d97027f9071a\","
                        + "\"type\":\"com.banca.cliente.creado.v1\",\"data\":{\"clienteId\":"
                        + "\"6f1c2a9e-4b7d-4c1e-9a1f-3e2d1c0b9a87\",\"nombre\":\"Jose\"}}"
            })
    void rechazaEventosMalFormadosSinReintentarlos(String payload) {
        assertThatThrownBy(() -> listener().recibir(registro(payload))).isInstanceOf(EventoInvalidoException.class);

        verifyNoInteractions(sincronizar);
    }

    @Test
    void elMensajeDeErrorNoReflejaElContenidoDelEvento() {
        assertThatThrownBy(() -> listener().interpretar("{<script>"))
                .isInstanceOf(EventoInvalidoException.class)
                .message()
                .doesNotContain("<script>");
    }
}
