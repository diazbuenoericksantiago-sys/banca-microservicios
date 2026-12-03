package com.banca.cliente.application.service;

import com.banca.cliente.application.command.ActualizarClienteCommand;
import com.banca.cliente.application.command.CrearClienteCommand;
import com.banca.cliente.application.model.ClienteResultado;
import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.application.port.in.ActualizarClienteUseCase;
import com.banca.cliente.application.port.in.ConsultarClienteUseCase;
import com.banca.cliente.application.port.in.CrearClienteUseCase;
import com.banca.cliente.application.port.in.EliminarClienteUseCase;
import com.banca.cliente.application.port.out.ClienteRepositoryPort;
import com.banca.cliente.application.port.out.EventoPublisherPort;
import com.banca.cliente.application.port.out.UnidadDeTrabajoPort;
import com.banca.cliente.application.port.out.UsuarioActualPort;
import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import com.banca.cliente.domain.exception.IdentificacionDuplicadaException;
import com.banca.cliente.domain.exception.OperacionNoPermitidaException;
import com.banca.cliente.domain.model.CambiosCliente;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.ClienteId;
import com.banca.cliente.domain.model.PoliticaContrasena;
import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Clock;

/**
 * Casos de uso de gestion de clientes.
 *
 * <p>Concentra el control de propiedad (IDOR / BOLA): un cliente solo ve y modifica sus propios datos y, si pide
 * los de otro, recibe "no encontrado" para no confirmar su existencia. El hash de contrasenas (costoso por
 * diseño) se calcula fuera de la transaccion para no retener conexiones del pool.
 */
public class ClienteService
        implements CrearClienteUseCase, ConsultarClienteUseCase, ActualizarClienteUseCase, EliminarClienteUseCase {

    private final ClienteRepositoryPort clientes;
    private final EventoPublisherPort eventos;
    private final PasswordHasher hasher;
    private final PoliticaContrasena politica;
    private final UsuarioActualPort usuarioActual;
    private final UnidadDeTrabajoPort unidadDeTrabajo;
    private final Clock clock;

    /**
     * Crea el servicio.
     *
     * @param dependencias puertos que necesita el servicio
     * @param politica politica de contrasenas
     * @param clock reloj del sistema
     */
    public ClienteService(Dependencias dependencias, PoliticaContrasena politica, Clock clock) {
        this.clientes = dependencias.clientes();
        this.eventos = dependencias.eventos();
        this.hasher = dependencias.hasher();
        this.usuarioActual = dependencias.usuarioActual();
        this.unidadDeTrabajo = dependencias.unidadDeTrabajo();
        this.politica = politica;
        this.clock = clock;
    }

    @Override
    public ClienteResultado crear(CrearClienteCommand comando) {
        politica.validar(comando.contrasena());
        String hash = hasher.hash(comando.contrasena());
        return unidadDeTrabajo.enTransaccion(() -> {
            if (clientes.existePorIdentificacion(comando.persona().identificacion())) {
                throw new IdentificacionDuplicadaException();
            }
            Cliente cliente = Cliente.crear(comando.persona(), hash, comando.estado(), clock.instant());
            return guardarYPublicar(cliente);
        });
    }

    @Override
    public ClienteResultado obtener(ClienteId clienteId) {
        autorizar(clienteId);
        return unidadDeTrabajo.soloLectura(() -> ClienteResultado.de(cargar(clienteId)));
    }

    @Override
    public ClienteResultado obtenerPropio() {
        return obtener(ClienteId.de(usuarioActual.sujeto()));
    }

    @Override
    public Pagina<ClienteResultado> listar(SolicitudPagina solicitud) {
        return unidadDeTrabajo.soloLectura(() -> clientes.listar(solicitud).map(ClienteResultado::de));
    }

    @Override
    public ClienteResultado actualizar(ClienteId clienteId, ActualizarClienteCommand comando, Long versionEsperada) {
        autorizar(clienteId);
        String hash = null;
        if (comando.contrasena() != null) {
            politica.validar(comando.contrasena());
            hash = hasher.hash(comando.contrasena());
        }
        CambiosCliente cambios = new CambiosCliente(
                comando.nombre(),
                comando.genero(),
                comando.edad(),
                comando.direccion(),
                comando.telefono(),
                comando.estado(),
                hash);
        if (!usuarioActual.esAdmin() && !cambios.soloDatosDeContacto()) {
            throw new OperacionNoPermitidaException();
        }
        return unidadDeTrabajo.enTransaccion(() -> {
            Cliente cliente = cargar(clienteId);
            cliente.verificarVersion(versionEsperada);
            cliente.aplicarCambios(cambios, clock.instant());
            return guardarYPublicar(cliente);
        });
    }

    @Override
    public void eliminar(ClienteId clienteId, Long versionEsperada) {
        unidadDeTrabajo.ejecutar(() -> {
            Cliente cliente = cargar(clienteId);
            cliente.verificarVersion(versionEsperada);
            cliente.eliminar(clock.instant());
            guardarYPublicar(cliente);
        });
    }

    private ClienteResultado guardarYPublicar(Cliente cliente) {
        Cliente guardado = clientes.guardar(cliente);
        eventos.publicar(cliente.extraerEventos());
        return ClienteResultado.de(guardado);
    }

    private Cliente cargar(ClienteId clienteId) {
        return clientes.buscarPorId(clienteId)
                .filter(cliente -> !cliente.estaEliminado())
                .orElseThrow(ClienteNoEncontradoException::new);
    }

    private void autorizar(ClienteId clienteId) {
        if (!usuarioActual.esAdmin() && !clienteId.toString().equals(usuarioActual.sujeto())) {
            throw new ClienteNoEncontradoException();
        }
    }

    /**
     * Puertos que necesita el servicio, agrupados para mantener un constructor legible.
     *
     * @param clientes repositorio de clientes
     * @param eventos publicador de eventos (outbox)
     * @param hasher algoritmo de hash de contrasenas
     * @param usuarioActual usuario autenticado
     * @param unidadDeTrabajo limites transaccionales
     */
    public record Dependencias(
            ClienteRepositoryPort clientes,
            EventoPublisherPort eventos,
            PasswordHasher hasher,
            UsuarioActualPort usuarioActual,
            UnidadDeTrabajoPort unidadDeTrabajo) {}
}
