package com.banca.cuenta.it;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

/** Cliente HTTP minimo para las pruebas: nunca lanza por codigo de estado, devuelve status, cabeceras y JSON. */
final class ApiDePrueba {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient http;

    ApiDePrueba(int puerto) {
        this.http = RestClient.builder().baseUrl("http://localhost:" + puerto).build();
    }

    Respuesta llamar(HttpMethod metodo, String ruta, String token, Object cuerpo, Map<String, String> cabeceras) {
        RestClient.RequestBodySpec solicitud = http.method(metodo).uri(ruta).headers(h -> {
            if (token != null) {
                h.setBearerAuth(token);
            }
            cabeceras.forEach(h::set);
        });
        if (cuerpo != null) {
            String contenido = cuerpo instanceof String texto ? texto : JSON.writeValueAsString(cuerpo);
            solicitud.contentType(MediaType.APPLICATION_JSON).body(contenido);
        }
        return solicitud.exchange((peticion, respuesta) -> {
            byte[] bytes = respuesta.getBody().readAllBytes();
            String texto = new String(bytes, StandardCharsets.UTF_8);
            JsonNode json = texto.isBlank() ? MissingNode.getInstance() : JSON.readTree(texto);
            return new Respuesta(respuesta.getStatusCode().value(), respuesta.getHeaders(), json, texto);
        });
    }

    Respuesta get(String ruta, String token) {
        return llamar(HttpMethod.GET, ruta, token, null, Map.of());
    }

    Respuesta post(String ruta, String token, Object cuerpo) {
        return llamar(HttpMethod.POST, ruta, token, cuerpo, Map.of());
    }

    /**
     * Registra un movimiento con una clave de idempotencia nueva.
     *
     * @param token token del usuario
     * @param numeroCuenta cuenta
     * @param valor valor con signo
     * @return respuesta
     */
    Respuesta movimiento(String token, String numeroCuenta, String valor) {
        return movimiento(token, numeroCuenta, valor, UUID.randomUUID());
    }

    Respuesta movimiento(String token, String numeroCuenta, String valor, UUID clave) {
        return llamar(
                HttpMethod.POST,
                "/api/movimientos",
                token,
                "{\"numeroCuenta\":\"" + numeroCuenta + "\",\"valor\":" + valor + "}",
                Map.of(IDEMPOTENCY_KEY, clave.toString()));
    }

    record Respuesta(int status, HttpHeaders cabeceras, JsonNode json, String texto) {

        String etag() {
            return cabeceras.getETag();
        }

        String codigo() {
            return json.path("code").asString();
        }
    }
}
