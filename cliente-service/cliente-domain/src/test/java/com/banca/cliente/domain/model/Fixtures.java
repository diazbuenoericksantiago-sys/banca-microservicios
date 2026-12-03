package com.banca.cliente.domain.model;

import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Instant;

/** Datos de prueba basados en los casos de uso del enunciado (identificaciones ficticias). */
public final class Fixtures {

    /** Instante fijo para pruebas deterministas. */
    public static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");

    /** Hash ficticio y reversible, solo para pruebas. */
    public static final PasswordHasher HASHER = new PasswordHasher() {
        @Override
        public String hash(String contrasena) {
            return "hash:" + contrasena;
        }

        @Override
        public boolean coincide(String contrasena, String hash) {
            return hash.equals("hash:" + contrasena);
        }
    };

    private Fixtures() {}

    /**
     * Datos de Jose Lema.
     *
     * @return datos personales validos
     */
    public static DatosPersona joseLema() {
        return new DatosPersona(
                "Jose Lema",
                Genero.MASCULINO,
                35,
                new Identificacion("1000000001"),
                "Otavalo sn y principal",
                new Telefono("098254785"));
    }

    /**
     * Cliente Jose Lema recien creado, con contrasena 1234.
     *
     * @return cliente activo
     */
    public static Cliente clienteJose() {
        return Cliente.crear(joseLema(), HASHER.hash("1234"), true, AHORA);
    }
}
