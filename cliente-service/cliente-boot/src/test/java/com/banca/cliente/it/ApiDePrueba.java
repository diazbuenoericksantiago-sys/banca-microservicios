package com.banca.cliente.it;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

/** Cliente HTTP minimo para las pruebas: nunca lanza por codigo de estado, devuelve status, cabeceras y JSON. */
final class ApiDePrueba {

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

    String token(String usuario, String contrasena) {
        Respuesta respuesta = post("/api/auth/token", null, Map.of("usuario", usuario, "contrasena", contrasena));
        if (respuesta.status() != 200) {
            throw new IllegalStateException("No se obtuvo token: " + respuesta.status());
        }
        return respuesta.json().get("accessToken").asString();
    }

    record Respuesta(int status, HttpHeaders cabeceras, JsonNode json, String texto) {

        String etag() {
            return cabeceras.getETag();
        }
    }
}
