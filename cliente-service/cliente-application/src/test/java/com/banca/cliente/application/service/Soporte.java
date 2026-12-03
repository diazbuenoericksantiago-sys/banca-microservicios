package com.banca.cliente.application.service;

import com.banca.cliente.application.port.out.UnidadDeTrabajoPort;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.DatosPersona;
import com.banca.cliente.domain.model.Genero;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.Telefono;
import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** Dobles de prueba compartidos por las pruebas de servicios. */
final class Soporte {

    static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);

    private Soporte() {}

    static DatosPersona joseLema() {
        return new DatosPersona(
                "Jose Lema",
                Genero.MASCULINO,
                35,
                new Identificacion("1000000001"),
                "Otavalo sn y principal",
                new Telefono("098254785"));
    }

    static Cliente clienteJose(PasswordHasher hasher) {
        Cliente cliente = Cliente.crear(joseLema(), hasher.hash("1234"), true, AHORA);
        cliente.extraerEventos();
        return cliente;
    }

    /** Hash reversible que cuenta las comparaciones, para verificar el uso del señuelo. */
    static final class HasherFalso implements PasswordHasher {

        final AtomicInteger comparaciones = new AtomicInteger();

        @Override
        public String hash(String contrasena) {
            return "hash:" + contrasena;
        }

        @Override
        public boolean coincide(String contrasena, String hash) {
            comparaciones.incrementAndGet();
            return hash.equals("hash:" + contrasena);
        }
    }

    /** Ejecuta el trabajo en el mismo hilo, sin transaccion real, y registra el tipo usado. */
    static final class UnidadDeTrabajoDirecta implements UnidadDeTrabajoPort {

        int escrituras;
        int lecturas;

        @Override
        public <T> T enTransaccion(Supplier<T> trabajo) {
            escrituras++;
            return trabajo.get();
        }

        @Override
        public <T> T soloLectura(Supplier<T> trabajo) {
            lecturas++;
            return trabajo.get();
        }
    }
}
