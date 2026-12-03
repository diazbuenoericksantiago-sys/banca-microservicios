package com.banca.cliente.infrastructure.adapter.in.rest;

import com.banca.cliente.domain.exception.VersionDesactualizadaException;

/** Conversion entre la version optimista del cliente y los encabezados {@code ETag} / {@code If-Match}. */
final class Etags {

    private Etags() {}

    /**
     * ETag fuerte de una version.
     *
     * @param version version del recurso
     * @return valor del encabezado {@code ETag}
     */
    static String de(long version) {
        return "\"" + version + "\"";
    }

    /**
     * Version esperada a partir de {@code If-Match}.
     *
     * @param ifMatch valor del encabezado, puede ser nulo
     * @return version, o {@code null} si no hay precondicion (ausente o {@code *})
     * @throws VersionDesactualizadaException si el valor no corresponde a ninguna version
     */
    static Long versionEsperada(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank() || "*".equals(ifMatch.strip())) {
            return null;
        }
        String valor = ifMatch.strip();
        if (valor.startsWith("W/")) {
            valor = valor.substring(2);
        }
        valor = valor.replace("\"", "");
        try {
            return Long.parseLong(valor);
        } catch (NumberFormatException e) {
            throw new VersionDesactualizadaException();
        }
    }
}
