package com.banca.cliente.application.service;

import static com.banca.cliente.application.service.Soporte.RELOJ;
import static com.banca.cliente.application.service.Soporte.clienteJose;
import static com.banca.cliente.application.service.Soporte.joseLema;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.banca.cliente.application.command.ActualizarClienteCommand;
import com.banca.cliente.application.command.CrearClienteCommand;
import com.banca.cliente.application.model.ClienteResultado;
import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.application.port.out.ClienteRepositoryPort;
import com.banca.cliente.application.port.out.EventoPublisherPort;
import com.banca.cliente.application.port.out.UsuarioActualPort;
import com.banca.cliente.domain.event.ClienteActualizado;
import com.banca.cliente.domain.event.ClienteCreado;
import com.banca.cliente.domain.event.ClienteEliminado;
import com.banca.cliente.domain.event.ClienteEvento;
import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import com.banca.cliente.domain.exception.DatoInvalidoException;
import com.banca.cliente.domain.exception.IdentificacionDuplicadaException;
import com.banca.cliente.domain.exception.OperacionNoPermitidaException;
import com.banca.cliente.domain.exception.VersionDesactualizadaException;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.domain.model.Genero;
import com.banca.cliente.domain.model.PoliticaContrasena;
import com.banca.cliente.domain.model.Telefono;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    @Mock
    private ClienteRepositoryPort clientes;

    @Mock
    private EventoPublisherPort eventos;

    @Mock
    private UsuarioActualPort usuario;

    @Captor
    private ArgumentCaptor<List<ClienteEvento>> publicados;

    private final Soporte.HasherFalso hasher = new Soporte.HasherFalso();
    private final Soporte.UnidadDeTrabajoDirecta unidad = new Soporte.UnidadDeTrabajoDirecta();
    private ClienteService service;
    private Cliente jose;

    @BeforeEach
    void setUp() {
        service = new ClienteService(
                new ClienteService.Dependencias(clientes, eventos, hasher, usuario, unidad),
                new PoliticaContrasena(4),
                RELOJ);
        jose = clienteJose(hasher);
    }

    private void comoAdmin() {
        when(usuario.esAdmin()).thenReturn(true);
    }

    private void comoCliente(ClienteId clienteId) {
        when(usuario.esAdmin()).thenReturn(false);
        when(usuario.sujeto()).thenReturn(clienteId.toString());
    }

    private void guardarDevuelveElMismo() {
        when(clientes.guardar(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    @Nested
    class Crear {

        @Test
        void registraElClienteConLaContrasenaHasheadaYPublicaElEvento() {
            when(clientes.existePorIdentificacion(joseLema().identificacion())).thenReturn(false);
            guardarDevuelveElMismo();

            ClienteResultado resultado = service.crear(new CrearClienteCommand(joseLema(), "1234", true));

            ArgumentCaptor<Cliente> guardado = ArgumentCaptor.forClass(Cliente.class);
            verify(clientes).guardar(guardado.capture());
            assertThat(guardado.getValue().getCredencial().hash()).isEqualTo("hash:1234");
            verify(eventos).publicar(publicados.capture());
            assertThat(publicados.getValue()).singleElement().isInstanceOf(ClienteCreado.class);
            assertThat(resultado.persona()).isEqualTo(joseLema());
            assertThat(resultado.estado()).isTrue();
            assertThat(resultado.version()).isZero();
            assertThat(unidad.escrituras).isEqualTo(1);
        }

        @Test
        void rechazaIdentificacionesDuplicadas() {
            when(clientes.existePorIdentificacion(joseLema().identificacion())).thenReturn(true);
            CrearClienteCommand comando = new CrearClienteCommand(joseLema(), "1234", true);

            assertThatThrownBy(() -> service.crear(comando)).isInstanceOf(IdentificacionDuplicadaException.class);
            verify(clientes, never()).guardar(any());
            verifyNoInteractions(eventos);
        }

        @Test
        void validaLaPoliticaDeContrasenaAntesDeAbrirLaTransaccion() {
            CrearClienteCommand comando = new CrearClienteCommand(joseLema(), "12", true);

            assertThatThrownBy(() -> service.crear(comando)).isInstanceOf(DatoInvalidoException.class);
            assertThat(unidad.escrituras).isZero();
        }
    }

    @Nested
    class Consultar {

        @Test
        void elAdministradorConsultaCualquierCliente() {
            comoAdmin();
            when(clientes.buscarPorId(jose.getClienteId())).thenReturn(Optional.of(jose));

            assertThat(service.obtener(jose.getClienteId()).clienteId()).isEqualTo(jose.getClienteId());
            assertThat(unidad.lecturas).isEqualTo(1);
        }

        @Test
        void unClienteConsultaSusPropiosDatos() {
            comoCliente(jose.getClienteId());
            when(clientes.buscarPorId(jose.getClienteId())).thenReturn(Optional.of(jose));

            assertThat(service.obtenerPropio().persona().nombre()).isEqualTo("Jose Lema");
        }

        @Test
        void unClienteQuePideDatosDeOtroRecibeNoEncontradoSinConsultarLaBase() {
            comoCliente(ClienteId.nuevo());
            ClienteId ajeno = jose.getClienteId();

            assertThatThrownBy(() -> service.obtener(ajeno)).isInstanceOf(ClienteNoEncontradoException.class);
            verifyNoInteractions(clientes);
        }

        @Test
        void losClientesEliminadosNoSonVisibles() {
            comoAdmin();
            jose.eliminar(Soporte.AHORA);
            when(clientes.buscarPorId(jose.getClienteId())).thenReturn(Optional.of(jose));
            ClienteId id = jose.getClienteId();

            assertThatThrownBy(() -> service.obtener(id)).isInstanceOf(ClienteNoEncontradoException.class);
        }

        @Test
        void listaPaginando() {
            SolicitudPagina solicitud = new SolicitudPagina(0, 10, "nombre", true);
            when(clientes.listar(solicitud)).thenReturn(new Pagina<>(List.of(jose), 0, 10, 1));

            Pagina<ClienteResultado> pagina = service.listar(solicitud);

            assertThat(pagina.contenido())
                    .extracting(ClienteResultado::clienteId)
                    .containsExactly(jose.getClienteId());
            assertThat(pagina.totalElementos()).isEqualTo(1);
        }
    }

    @Nested
    class Actualizar {

        @Test
        void unClienteActualizaSuContactoYContrasena() {
            comoCliente(jose.getClienteId());
            when(clientes.buscarPorId(jose.getClienteId())).thenReturn(Optional.of(jose));
            guardarDevuelveElMismo();
            ActualizarClienteCommand comando =
                    new ActualizarClienteCommand(null, null, null, "Otavalo y Bolivar", null, null, "5678");

            ClienteResultado resultado = service.actualizar(jose.getClienteId(), comando, 0L);

            assertThat(resultado.persona().direccion()).isEqualTo("Otavalo y Bolivar");
            assertThat(jose.getCredencial().hash()).isEqualTo("hash:5678");
            verify(eventos).publicar(publicados.capture());
            assertThat(publicados.getValue()).singleElement().isInstanceOf(ClienteActualizado.class);
        }

        @Test
        void unClienteNoPuedeCambiarSuEstadoNiSusDatosAdministrativos() {
            comoCliente(jose.getClienteId());
            ActualizarClienteCommand comando = new ActualizarClienteCommand(null, null, null, null, null, false, null);
            ClienteId id = jose.getClienteId();

            assertThatThrownBy(() -> service.actualizar(id, comando, null))
                    .isInstanceOf(OperacionNoPermitidaException.class);
            verifyNoInteractions(clientes);
        }

        @Test
        void elAdministradorReemplazaLosDatos() {
            comoAdmin();
            when(clientes.buscarPorId(jose.getClienteId())).thenReturn(Optional.of(jose));
            guardarDevuelveElMismo();
            ActualizarClienteCommand comando = new ActualizarClienteCommand(
                    "Jose Lema Ruiz",
                    Genero.MASCULINO,
                    36,
                    "Otavalo sn y principal",
                    new Telefono("098254785"),
                    false,
                    null);

            ClienteResultado resultado = service.actualizar(jose.getClienteId(), comando, null);

            assertThat(resultado.persona().nombre()).isEqualTo("Jose Lema Ruiz");
            assertThat(resultado.estado()).isFalse();
            assertThat(jose.getCredencial().hash()).isEqualTo("hash:1234");
        }

        @Test
        void rechazaLaActualizacionSiLaVersionCambio() {
            comoAdmin();
            when(clientes.buscarPorId(jose.getClienteId())).thenReturn(Optional.of(jose));
            ActualizarClienteCommand comando =
                    new ActualizarClienteCommand("Otro Nombre", null, null, null, null, null, null);
            ClienteId id = jose.getClienteId();

            assertThatThrownBy(() -> service.actualizar(id, comando, 9L))
                    .isInstanceOf(VersionDesactualizadaException.class);
            verify(clientes, never()).guardar(any());
        }

        @Test
        void validaLaContrasenaNueva() {
            comoAdmin();
            ActualizarClienteCommand comando = new ActualizarClienteCommand(null, null, null, null, null, null, "1");
            ClienteId id = jose.getClienteId();

            assertThatThrownBy(() -> service.actualizar(id, comando, null)).isInstanceOf(DatoInvalidoException.class);
        }
    }

    @Nested
    class Eliminar {

        @Test
        void eliminaLogicamenteYPublicaElEvento() {
            when(clientes.buscarPorId(jose.getClienteId())).thenReturn(Optional.of(jose));
            guardarDevuelveElMismo();

            service.eliminar(jose.getClienteId(), null);

            assertThat(jose.estaEliminado()).isTrue();
            verify(eventos).publicar(publicados.capture());
            assertThat(publicados.getValue()).singleElement().isInstanceOf(ClienteEliminado.class);
        }

        @Test
        void eliminarUnClienteInexistenteDevuelveNoEncontrado() {
            ClienteId id = ClienteId.nuevo();
            when(clientes.buscarPorId(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.eliminar(id, null)).isInstanceOf(ClienteNoEncontradoException.class);
        }
    }
}
