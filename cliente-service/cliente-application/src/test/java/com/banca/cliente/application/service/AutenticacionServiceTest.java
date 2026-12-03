package com.banca.cliente.application.service;

import static com.banca.cliente.application.service.Soporte.RELOJ;
import static com.banca.cliente.application.service.Soporte.clienteJose;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.banca.cliente.application.model.Credenciales;
import com.banca.cliente.application.model.Rol;
import com.banca.cliente.application.model.TokenEmitido;
import com.banca.cliente.application.port.out.ClienteRepositoryPort;
import com.banca.cliente.application.port.out.OperadorRepositoryPort;
import com.banca.cliente.application.port.out.TokenIssuerPort;
import com.banca.cliente.domain.exception.CredencialesInvalidasException;
import com.banca.cliente.domain.exception.DatoInvalidoException;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.Operador;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AutenticacionServiceTest {

    private static final Identificacion ID_JOSE = new Identificacion("1000000001");
    private static final String CLAVE_ADMIN = "Admin-Segura-2026";

    @Mock
    private ClienteRepositoryPort clientes;

    @Mock
    private OperadorRepositoryPort operadores;

    @Mock
    private TokenIssuerPort tokens;

    private final Soporte.HasherFalso hasher = new Soporte.HasherFalso();
    private AutenticacionService service;

    @BeforeEach
    void setUp() {
        service = new AutenticacionService(
                clientes, operadores, hasher, tokens, new Soporte.UnidadDeTrabajoDirecta(), RELOJ);
    }

    @Test
    void unOperadorConCredencialesCorrectasRecibeUnTokenDeAdministrador() {
        Operador admin = Operador.crear("admin", hasher.hash(CLAVE_ADMIN));
        when(operadores.buscarPorUsuario("admin")).thenReturn(Optional.of(admin));
        TokenEmitido emitido = new TokenEmitido("jwt", 900, Rol.ADMIN);
        when(tokens.emitir(admin.getId().toString(), Rol.ADMIN)).thenReturn(emitido);

        assertThat(service.autenticar(new Credenciales("admin", CLAVE_ADMIN))).isEqualTo(emitido);
        verify(operadores).guardar(admin);
    }

    @Test
    void unFalloDelOperadorSeRegistraAunqueLaAutenticacionFalle() {
        Operador admin = Operador.crear("admin", hasher.hash(CLAVE_ADMIN));
        when(operadores.buscarPorUsuario("admin")).thenReturn(Optional.of(admin));
        Credenciales credenciales = new Credenciales("admin", "incorrecta");

        assertThatThrownBy(() -> service.autenticar(credenciales)).isInstanceOf(CredencialesInvalidasException.class);
        verify(operadores).guardar(admin);
        assertThat(admin.getCredencial().intentos().fallidos()).isEqualTo(1);
        verifyNoInteractions(tokens);
    }

    @Test
    void unClienteSeAutenticaConSuIdentificacionYRecibeSuClienteIdComoSujeto() {
        Cliente jose = clienteJose(hasher);
        when(operadores.buscarPorUsuario("1000000001")).thenReturn(Optional.empty());
        when(clientes.buscarPorIdentificacion(ID_JOSE)).thenReturn(Optional.of(jose));
        when(tokens.emitir(jose.getClienteId().toString(), Rol.CLIENTE))
                .thenReturn(new TokenEmitido("jwt", 900, Rol.CLIENTE));

        assertThat(service.autenticar(new Credenciales("1000000001", "1234")).rol())
                .isEqualTo(Rol.CLIENTE);
        verify(clientes).guardar(jose);
    }

    @Test
    void unClienteConContrasenaIncorrectaRecibeElErrorGenerico() {
        Cliente jose = clienteJose(hasher);
        when(operadores.buscarPorUsuario("1000000001")).thenReturn(Optional.empty());
        when(clientes.buscarPorIdentificacion(ID_JOSE)).thenReturn(Optional.of(jose));
        Credenciales credenciales = new Credenciales("1000000001", "0000");

        assertThatThrownBy(() -> service.autenticar(credenciales))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Usuario o contrasena incorrectos");
        verify(clientes).guardar(jose);
    }

    @Test
    void unUsuarioInexistenteSeComparaContraElSenueloParaNoRevelarseConElTiempo() {
        when(operadores.buscarPorUsuario("nadie")).thenReturn(Optional.empty());
        int antes = hasher.comparaciones.get();
        Credenciales credenciales = new Credenciales("nadie", "x");

        assertThatThrownBy(() -> service.autenticar(credenciales)).isInstanceOf(CredencialesInvalidasException.class);
        assertThat(hasher.comparaciones.get()).isEqualTo(antes + 1);
        verifyNoInteractions(clientes);
    }

    @Test
    void credencialesNulasProducenElErrorGenerico() {
        Credenciales credenciales = new Credenciales(null, null);

        assertThatThrownBy(() -> service.autenticar(credenciales)).isInstanceOf(CredencialesInvalidasException.class);
        verifyNoInteractions(operadores, clientes);
    }

    @Test
    void creaElOperadorInicialSoloSiNoExiste() {
        when(operadores.buscarPorUsuario("admin")).thenReturn(Optional.empty());

        assertThat(service.asegurarOperador("admin", CLAVE_ADMIN)).isTrue();

        ArgumentCaptor<Operador> creado = ArgumentCaptor.forClass(Operador.class);
        verify(operadores).guardar(creado.capture());
        assertThat(creado.getValue().getCredencial().hash()).isEqualTo("hash:" + CLAVE_ADMIN);
    }

    @Test
    void noModificaUnOperadorExistente() {
        when(operadores.buscarPorUsuario("admin"))
                .thenReturn(Optional.of(Operador.crear("admin", hasher.hash(CLAVE_ADMIN))));

        assertThat(service.asegurarOperador("admin", CLAVE_ADMIN)).isFalse();
        verify(operadores, never()).guardar(any());
    }

    @Test
    void exigeUnaContrasenaRobustaParaElOperador() {
        assertThatThrownBy(() -> service.asegurarOperador("admin", "corta")).isInstanceOf(DatoInvalidoException.class);
    }
}
