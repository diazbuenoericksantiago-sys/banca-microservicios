package com.banca.cliente.domain.model;

import static com.banca.cliente.domain.model.Fixtures.AHORA;
import static com.banca.cliente.domain.model.Fixtures.HASHER;
import static com.banca.cliente.domain.model.Fixtures.clienteJose;
import static com.banca.cliente.domain.model.Fixtures.joseLema;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cliente.domain.event.ClienteActualizado;
import com.banca.cliente.domain.event.ClienteCreado;
import com.banca.cliente.domain.event.ClienteEliminado;
import com.banca.cliente.domain.event.ClienteEvento;
import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import com.banca.cliente.domain.exception.VersionDesactualizadaException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Prueba unitaria de la entidad de dominio Cliente (F5). */
@DisplayName("Cliente")
class ClienteTest {

    private static final Instant DESPUES = AHORA.plusSeconds(60);

    @Nested
    @DisplayName("al crearse")
    class Creacion {

        @Test
        @DisplayName("hereda los datos de Persona y queda activo con identificador opaco")
        void heredaDatosDePersona() {
            Cliente cliente = clienteJose();

            assertThat(cliente).isInstanceOf(Persona.class);
            assertThat(cliente.getNombre()).isEqualTo("Jose Lema");
            assertThat(cliente.getGenero()).isEqualTo(Genero.MASCULINO);
            assertThat(cliente.getEdad()).isEqualTo(35);
            assertThat(cliente.getIdentificacion()).isEqualTo(new Identificacion("1000000001"));
            assertThat(cliente.getDireccion()).isEqualTo("Otavalo sn y principal");
            assertThat(cliente.getTelefono()).isEqualTo(new Telefono("098254785"));
            assertThat(cliente.isEstado()).isTrue();
            assertThat(cliente.puedeIngresar()).isTrue();
            assertThat(cliente.estaEliminado()).isFalse();
            assertThat(cliente.getClienteId().valor()).isNotNull();
            assertThat(cliente.getAuditoria()).isEqualTo(Auditoria.nueva(AHORA));
        }

        @Test
        @DisplayName("guarda solo el hash de la contrasena y registra el evento ClienteCreado")
        void registraEventoCreado() {
            Cliente cliente = clienteJose();

            List<ClienteEvento> eventos = cliente.extraerEventos();

            assertThat(cliente.getCredencial().hash()).isEqualTo("hash:1234");
            assertThat(eventos).singleElement().isInstanceOfSatisfying(ClienteCreado.class, evento -> {
                assertThat(evento.clienteId()).isEqualTo(cliente.getClienteId());
                assertThat(evento.nombre()).isEqualTo("Jose Lema");
                assertThat(evento.estado()).isTrue();
                assertThat(evento.version()).isZero();
                assertThat(evento.ocurridoEn()).isEqualTo(AHORA);
                assertThat(evento.eventoId()).isNotNull();
            });
            assertThat(cliente.extraerEventos()).isEmpty();
        }

        @Test
        @DisplayName("no expone datos sensibles en toString")
        void toStringSinDatosSensibles() {
            Cliente cliente = clienteJose();

            assertThat(cliente.toString())
                    .contains(cliente.getClienteId().toString())
                    .doesNotContain("1000000001")
                    .doesNotContain("hash:1234");
        }
    }

    @Nested
    @DisplayName("al modificarse")
    class Modificacion {

        @Test
        @DisplayName("un cambio parcial conserva el resto de datos y emite ClienteActualizado con la version siguiente")
        void cambioParcial() {
            Cliente cliente = clienteJose();
            cliente.extraerEventos();

            cliente.aplicarCambios(
                    new CambiosCliente(null, null, null, "Otavalo y Bolivar", new Telefono("0991234567"), null, null),
                    DESPUES);

            assertThat(cliente.getNombre()).isEqualTo("Jose Lema");
            assertThat(cliente.getDireccion()).isEqualTo("Otavalo y Bolivar");
            assertThat(cliente.getTelefono().valor()).isEqualTo("0991234567");
            assertThat(cliente.getAuditoria().actualizadoEn()).isEqualTo(DESPUES);
            assertThat(cliente.extraerEventos())
                    .singleElement()
                    .isInstanceOfSatisfying(
                            ClienteActualizado.class,
                            evento -> assertThat(evento.version()).isEqualTo(1));
        }

        @Test
        @DisplayName("un reemplazo completo cambia datos, estado y contrasena reiniciando los intentos fallidos")
        void reemplazoCompleto() {
            Cliente cliente = clienteJose();
            cliente.autenticar("mala", HASHER, AHORA);

            cliente.aplicarCambios(
                    new CambiosCliente(
                            "Jose Lema Ruiz",
                            Genero.OTRO,
                            36,
                            "Otavalo sn y principal",
                            new Telefono("098254785"),
                            false,
                            "hash:nueva"),
                    DESPUES);

            assertThat(cliente.getNombre()).isEqualTo("Jose Lema Ruiz");
            assertThat(cliente.getGenero()).isEqualTo(Genero.OTRO);
            assertThat(cliente.getEdad()).isEqualTo(36);
            assertThat(cliente.isEstado()).isFalse();
            assertThat(cliente.getCredencial()).isEqualTo(Credencial.nueva("hash:nueva"));
        }

        @Test
        @DisplayName("valida la precondicion de version (If-Match)")
        void validaVersion() {
            Cliente cliente = clienteJose();

            cliente.verificarVersion(null);
            cliente.verificarVersion(0L);

            assertThatThrownBy(() -> cliente.verificarVersion(3L)).isInstanceOf(VersionDesactualizadaException.class);
        }
    }

    @Nested
    @DisplayName("al eliminarse")
    class Eliminacion {

        @Test
        @DisplayName("queda inactivo, invisible y emite ClienteEliminado")
        void eliminacionLogica() {
            Cliente cliente = clienteJose();
            cliente.extraerEventos();

            cliente.eliminar(DESPUES);

            assertThat(cliente.isEstado()).isFalse();
            assertThat(cliente.estaEliminado()).isTrue();
            assertThat(cliente.puedeIngresar()).isFalse();
            assertThat(cliente.getAuditoria().eliminadoEn()).isEqualTo(DESPUES);
            assertThat(cliente.extraerEventos())
                    .singleElement()
                    .isInstanceOfSatisfying(ClienteEliminado.class, evento -> {
                        assertThat(evento.estado()).isFalse();
                        assertThat(evento.version()).isEqualTo(1);
                    });
        }

        @Test
        @DisplayName("un cliente eliminado no puede modificarse ni eliminarse otra vez")
        void eliminadoEsInvisible() {
            Cliente cliente = clienteJose();
            cliente.eliminar(DESPUES);
            CambiosCliente cambios = new CambiosCliente("Otro Nombre", null, null, null, null, null, null);

            assertThatThrownBy(() -> cliente.eliminar(DESPUES)).isInstanceOf(ClienteNoEncontradoException.class);
            assertThatThrownBy(() -> cliente.aplicarCambios(cambios, DESPUES))
                    .isInstanceOf(ClienteNoEncontradoException.class);
        }
    }

    @Nested
    @DisplayName("al autenticarse")
    class Autenticacion {

        @Test
        @DisplayName("acepta la contrasena correcta")
        void contrasenaCorrecta() {
            assertThat(clienteJose().autenticar("1234", HASHER, AHORA)).isTrue();
        }

        @Test
        @DisplayName("se bloquea 15 minutos tras 5 intentos fallidos, incluso con la contrasena correcta")
        void bloqueoPorFuerzaBruta() {
            Cliente cliente = clienteJose();
            for (int i = 0; i < IntentosAcceso.MAX_FALLIDOS; i++) {
                assertThat(cliente.autenticar("0000", HASHER, AHORA)).isFalse();
            }

            assertThat(cliente.autenticar("1234", HASHER, AHORA.plusSeconds(60)))
                    .isFalse();
            assertThat(cliente.autenticar("1234", HASHER, AHORA.plus(IntentosAcceso.DURACION_BLOQUEO)))
                    .isTrue();
        }

        @Test
        @DisplayName("un cliente inactivo no puede ingresar aunque la contrasena sea correcta")
        void clienteInactivo() {
            Cliente cliente = Cliente.crear(joseLema(), HASHER.hash("1234"), false, AHORA);

            assertThat(cliente.autenticar("1234", HASHER, AHORA)).isFalse();
        }
    }

    @Test
    @DisplayName("se reconstituye desde el almacenamiento sin generar eventos")
    void reconstitucion() {
        Cliente original = clienteJose();
        Auditoria auditoria = new Auditoria(AHORA, DESPUES, null, 7);

        Cliente cliente = Cliente.reconstituir(
                original.getClienteId(), original.datosPersona(), original.getCredencial(), true, auditoria);

        assertThat(cliente.extraerEventos()).isEmpty();
        assertThat(cliente.getAuditoria().version()).isEqualTo(7);
        assertThat(cliente.datosPersona()).isEqualTo(joseLema());
    }
}
