package com.banca.cliente.application.service;

import com.banca.cliente.application.model.Credenciales;
import com.banca.cliente.application.model.Rol;
import com.banca.cliente.application.model.TokenEmitido;
import com.banca.cliente.application.port.in.AutenticarUseCase;
import com.banca.cliente.application.port.in.RegistrarOperadorUseCase;
import com.banca.cliente.application.port.out.ClienteRepositoryPort;
import com.banca.cliente.application.port.out.OperadorRepositoryPort;
import com.banca.cliente.application.port.out.TokenIssuerPort;
import com.banca.cliente.application.port.out.UnidadDeTrabajoPort;
import com.banca.cliente.domain.exception.CredencialesInvalidasException;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.Operador;
import com.banca.cliente.domain.model.PoliticaContrasena;
import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Autenticacion de operadores (por usuario) y clientes (por identificacion).
 *
 * <p>Medidas contra enumeracion y fuerza bruta:
 *
 * <ul>
 *   <li>Todos los fallos producen el mismo error.
 *   <li>Si el usuario no existe se compara contra un hash señuelo, para que el tiempo de respuesta no revele si
 *       existe.
 *   <li>El contador de intentos fallidos se confirma aunque la autenticacion falle.
 * </ul>
 */
public class AutenticacionService implements AutenticarUseCase, RegistrarOperadorUseCase {

    /** Politica para operadores: mas estricta que la de clientes. */
    public static final PoliticaContrasena POLITICA_OPERADOR = new PoliticaContrasena(12);

    private final ClienteRepositoryPort clientes;
    private final OperadorRepositoryPort operadores;
    private final PasswordHasher hasher;
    private final TokenIssuerPort tokens;
    private final UnidadDeTrabajoPort unidadDeTrabajo;
    private final Clock clock;
    private final String hashSenuelo;

    /**
     * Crea el servicio.
     *
     * @param clientes repositorio de clientes
     * @param operadores repositorio de operadores
     * @param hasher algoritmo de hash
     * @param tokens emisor de tokens
     * @param unidadDeTrabajo limites transaccionales
     * @param clock reloj del sistema
     */
    public AutenticacionService(
            ClienteRepositoryPort clientes,
            OperadorRepositoryPort operadores,
            PasswordHasher hasher,
            TokenIssuerPort tokens,
            UnidadDeTrabajoPort unidadDeTrabajo,
            Clock clock) {
        this.clientes = clientes;
        this.operadores = operadores;
        this.hasher = hasher;
        this.tokens = tokens;
        this.unidadDeTrabajo = unidadDeTrabajo;
        this.clock = clock;
        this.hashSenuelo = hasher.hash(UUID.randomUUID().toString());
    }

    @Override
    public TokenEmitido autenticar(Credenciales credenciales) {
        Optional<Sesion> sesion = unidadDeTrabajo.enTransaccion(() -> intentar(credenciales, clock.instant()));
        return sesion.map(s -> tokens.emitir(s.sujeto(), s.rol())).orElseThrow(CredencialesInvalidasException::new);
    }

    @Override
    public boolean asegurarOperador(String usuario, String contrasena) {
        POLITICA_OPERADOR.validar(contrasena);
        return unidadDeTrabajo.enTransaccion(() -> {
            if (operadores.buscarPorUsuario(usuario).isPresent()) {
                return false;
            }
            operadores.guardar(Operador.crear(usuario, hasher.hash(contrasena)));
            return true;
        });
    }

    private Optional<Sesion> intentar(Credenciales credenciales, Instant ahora) {
        String usuario = credenciales.usuario();
        String contrasena = credenciales.contrasena();
        Optional<Operador> operador = usuario == null ? Optional.empty() : operadores.buscarPorUsuario(usuario);
        if (operador.isPresent()) {
            Operador encontrado = operador.get();
            boolean exitoso = encontrado.autenticar(contrasena, hasher, ahora);
            operadores.guardar(encontrado);
            return exitoso ? Optional.of(new Sesion(encontrado.getId().toString(), Rol.ADMIN)) : Optional.empty();
        }
        Optional<Cliente> cliente = Identificacion.esValida(usuario)
                ? clientes.buscarPorIdentificacion(new Identificacion(usuario))
                : Optional.empty();
        if (cliente.isPresent()) {
            Cliente encontrado = cliente.get();
            boolean exitoso = encontrado.autenticar(contrasena, hasher, ahora);
            clientes.guardar(encontrado);
            return exitoso
                    ? Optional.of(new Sesion(encontrado.getClienteId().toString(), Rol.CLIENTE))
                    : Optional.empty();
        }
        hasher.coincide(contrasena == null ? "" : contrasena, hashSenuelo);
        return Optional.empty();
    }

    private record Sesion(String sujeto, Rol rol) {}
}
