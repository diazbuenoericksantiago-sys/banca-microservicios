package com.banca.platform.crypto;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * Peticion con el cuerpo ya descifrado y presentada al resto de la aplicacion como JSON.
 */
class JweRequestWrapper extends HttpServletRequestWrapper {

    private final byte[] body;
    private final boolean forceAcceptJson;

    /**
     * Crea el envoltorio.
     *
     * @param request peticion original
     * @param body cuerpo descifrado, o {@code null} para conservar el original
     * @param forceAcceptJson si los controladores deben producir JSON (la respuesta se cifra despues)
     */
    JweRequestWrapper(HttpServletRequest request, byte[] body, boolean forceAcceptJson) {
        super(request);
        this.body = body;
        this.forceAcceptJson = forceAcceptJson;
    }

    @Override
    public ServletInputStream getInputStream() throws java.io.IOException {
        if (body == null) {
            return super.getInputStream();
        }
        ByteArrayInputStream in = new ByteArrayInputStream(body);
        return new ServletInputStream() {
            @Override
            public boolean isFinished() {
                return in.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener listener) {
                throw new UnsupportedOperationException("Lectura asincrona no soportada");
            }

            @Override
            public int read() {
                return in.read();
            }
        };
    }

    @Override
    public BufferedReader getReader() throws java.io.IOException {
        return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
    }

    @Override
    public String getContentType() {
        return body == null ? super.getContentType() : MediaType.APPLICATION_JSON_VALUE;
    }

    @Override
    public int getContentLength() {
        return body == null ? super.getContentLength() : body.length;
    }

    @Override
    public long getContentLengthLong() {
        return body == null ? super.getContentLengthLong() : body.length;
    }

    @Override
    public String getHeader(String name) {
        String override = override(name);
        return override != null ? override : super.getHeader(name);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        String override = override(name);
        return override != null ? Collections.enumeration(java.util.List.of(override)) : super.getHeaders(name);
    }

    private String override(String name) {
        if (body != null && HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(name)) {
            return MediaType.APPLICATION_JSON_VALUE;
        }
        if (forceAcceptJson && HttpHeaders.ACCEPT.equalsIgnoreCase(name)) {
            return MediaType.APPLICATION_JSON_VALUE;
        }
        return null;
    }
}
