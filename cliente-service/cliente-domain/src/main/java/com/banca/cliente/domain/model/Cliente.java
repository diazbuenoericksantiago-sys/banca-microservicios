package com.banca.cliente.domain.model;

import com.banca.cliente.domain.event.ClienteActualizado;
import com.banca.cliente.domain.event.ClienteCreado;
import com.banca.cliente.domain.event.ClienteEliminado;
import com.banca.cliente.domain.event.ClienteEvento;
import com.banca.cliente.domain.exception.ClienteNoEncontradoException;
import com.banca.cliente.domain.exception.VersionDesactualizadaException;
import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Agregado raiz del contexto: un cliente del banco, que hereda los datos de {@link Persona}.
 *
 * <p>Cada cambio de estado registra un evento de dominio que la capa de aplicacion publica mediante el outbox
 * transaccional. La eliminacion es logica: el cliente queda inactivo e invisible, pero sus datos se conservan
 * para auditoria y para los reportes historicos.
 */
public final class Cliente extends Persona {

    private final ClienteId clienteId;
    private Credencial credencial;
    private boolean estado;
    private Auditoria auditoria;
    private final List<ClienteEvento> eventos = new ArrayList<>();

    private Cliente(
            ClienteId clienteId, DatosPersona datos, Credencial credencial, boolean estado, Auditoria auditoria) {
        super(datos);
        this.clienteId = Objects.requireNonNull(clienteId, "clienteId");
        this.credencial = Objects.requireNonNull(credencial, "credencial");
        this.estado = estado;
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria");
    }

    /**
     * Registra un cliente nuevo (Factory Method).
     *
     * @param datos datos personales validados
     * @param hashContrasena hash de la contrasena
     * @param estado estado inicial
     * @param ahora instante de creacion
     * @return cliente nuevo con el evento {@link ClienteCreado} pendiente de publicar
     */
    public static Cliente crear(DatosPersona datos, String hashContrasena, boolean estado, Instant ahora) {
        Cliente cliente =
                new Cliente(ClienteId.nuevo(), datos, Credencial.nueva(hashContrasena), estado, Auditoria.nueva(ahora));
        cliente.eventos.add(
                new ClienteCreado(UUID.randomUUID(), cliente.clienteId, cliente.getNombre(), estado, 0, ahora));
        return cliente;
    }

    /**
     * Reconstruye un cliente desde su almacenamiento, sin generar eventos.
     *
     * @param clienteId identificador publico
     * @param datos datos personales
     * @param credencial credencial
     * @param estado estado
     * @param auditoria datos de ciclo de vida
     * @return cliente
     */
    public static Cliente reconstituir(
            ClienteId clienteId, DatosPersona datos, Credencial credencial, boolean estado, Auditoria auditoria) {
        return new Cliente(clienteId, datos, credencial, estado, auditoria);
    }

    /**
     * Aplica un reemplazo completo o parcial de datos.
     *
     * @param cambios cambios a aplicar; los {@code null} se conservan
     * @param ahora instante del cambio
     * @throws ClienteNoEncontradoException si el cliente fue eliminado
     */
    public void aplicarCambios(CambiosCliente cambios, Instant ahora) {
        verificarNoEliminado();
        DatosPersona actual = datosPersona();
        reemplazarDatos(new DatosPersona(
                valorO(cambios.nombre(), actual.nombre()),
                valorO(cambios.genero(), actual.genero()),
                valorO(cambios.edad(), actual.edad()),
                actual.identificacion(),
                valorO(cambios.direccion(), actual.direccion()),
                valorO(cambios.telefono(), actual.telefono())));
        estado = valorO(cambios.estado(), estado);
        if (cambios.hashContrasena() != null) {
            credencial = Credencial.nueva(cambios.hashContrasena());
        }
        auditoria = new Auditoria(auditoria.creadoEn(), ahora, null, auditoria.version());
        eventos.add(
                new ClienteActualizado(UUID.randomUUID(), clienteId, getNombre(), estado, versionSiguiente(), ahora));
    }

    /**
     * Elimina logicamente al cliente: queda inactivo y deja de ser visible.
     *
     * @param ahora instante de la eliminacion
     * @throws ClienteNoEncontradoException si ya estaba eliminado
     */
    public void eliminar(Instant ahora) {
        verificarNoEliminado();
        estado = false;
        auditoria = new Auditoria(auditoria.creadoEn(), ahora, ahora, auditoria.version());
        eventos.add(new ClienteEliminado(UUID.randomUUID(), clienteId, getNombre(), false, versionSiguiente(), ahora));
    }

    /**
     * Verifica la contrasena y actualiza el control de intentos fallidos.
     *
     * <p>La contrasena se evalua aun si el cliente esta inactivo, para no revelar su estado por diferencias de
     * tiempo de respuesta.
     *
     * @param contrasena contrasena en claro
     * @param hasher algoritmo de hash
     * @param ahora instante actual
     * @return {@code true} si puede ingresar
     */
    public boolean autenticar(String contrasena, PasswordHasher hasher, Instant ahora) {
        Credencial.Verificacion verificacion = credencial.verificar(contrasena, hasher, ahora);
        credencial = verificacion.credencial();
        return verificacion.exitosa() && puedeIngresar();
    }

    /**
     * Valida la precondicion {@code If-Match} del cliente HTTP.
     *
     * @param versionEsperada version que el cliente leyo, o {@code null} si no envio precondicion
     * @throws VersionDesactualizadaException si la version cambio
     */
    public void verificarVersion(Long versionEsperada) {
        if (versionEsperada != null && versionEsperada != auditoria.version()) {
            throw new VersionDesactualizadaException();
        }
    }

    /**
     * Entrega y limpia los eventos pendientes de publicar.
     *
     * @return eventos en orden de ocurrencia
     */
    public List<ClienteEvento> extraerEventos() {
        List<ClienteEvento> pendientes = List.copyOf(eventos);
        eventos.clear();
        return pendientes;
    }

    /**
     * Indica si el cliente puede autenticarse.
     *
     * @return {@code true} si esta activo y no fue eliminado
     */
    public boolean puedeIngresar() {
        return estado && !estaEliminado();
    }

    /**
     * Indica si el cliente fue eliminado logicamente.
     *
     * @return {@code true} si fue eliminado
     */
    public boolean estaEliminado() {
        return auditoria.eliminadoEn() != null;
    }

    private void verificarNoEliminado() {
        if (estaEliminado()) {
            throw new ClienteNoEncontradoException();
        }
    }

    private long versionSiguiente() {
        return auditoria.version() + 1;
    }

    private static <T> T valorO(T nuevo, T actual) {
        return nuevo != null ? nuevo : actual;
    }

    /**
     * Identificador publico.
     *
     * @return clienteId
     */
    public ClienteId getClienteId() {
        return clienteId;
    }

    /**
     * Credencial de acceso.
     *
     * @return credencial con el hash de la contrasena
     */
    public Credencial getCredencial() {
        return credencial;
    }

    /**
     * Estado del cliente.
     *
     * @return {@code true} si esta activo
     */
    public boolean isEstado() {
        return estado;
    }

    /**
     * Datos de ciclo de vida.
     *
     * @return auditoria
     */
    public Auditoria getAuditoria() {
        return auditoria;
    }

    @Override
    public String toString() {
        return "Cliente[clienteId=" + clienteId + ", estado=" + estado + ", version=" + auditoria.version() + "]";
    }
}
