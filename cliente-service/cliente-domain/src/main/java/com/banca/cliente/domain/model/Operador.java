package com.banca.cliente.domain.model;

import com.banca.cliente.domain.exception.DatoInvalidoException;
import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Operador interno del banco con rol de administrador. Gestiona clientes, cuentas y movimientos.
 *
 * <p>Su usuario empieza siempre con una letra, por lo que nunca se confunde con la identificacion numerica de un
 * cliente al autenticarse.
 */
public final class Operador {

    private static final Pattern PATRON_USUARIO = Pattern.compile("^[a-z][a-z0-9._-]{2,49}$");

    private final UUID id;
    private final String usuario;
    private Credencial credencial;
    private final long version;

    private Operador(UUID id, String usuario, Credencial credencial, long version) {
        if (usuario == null || !PATRON_USUARIO.matcher(usuario).matches()) {
            throw new DatoInvalidoException(
                    "usuario", "Debe iniciar con una letra minuscula y tener de 3 a 50 caracteres");
        }
        this.id = Objects.requireNonNull(id, "id");
        this.usuario = usuario;
        this.credencial = Objects.requireNonNull(credencial, "credencial");
        this.version = version;
    }

    /**
     * Registra un operador nuevo.
     *
     * @param usuario nombre de usuario
     * @param hashContrasena hash de la contrasena
     * @return operador
     */
    public static Operador crear(String usuario, String hashContrasena) {
        return new Operador(UUID.randomUUID(), usuario, Credencial.nueva(hashContrasena), 0);
    }

    /**
     * Reconstruye un operador desde su almacenamiento.
     *
     * @param id identificador
     * @param usuario nombre de usuario
     * @param credencial credencial
     * @param version version
     * @return operador
     */
    public static Operador reconstituir(UUID id, String usuario, Credencial credencial, long version) {
        return new Operador(id, usuario, credencial, version);
    }

    /**
     * Verifica la contrasena y actualiza el control de intentos fallidos.
     *
     * @param contrasena contrasena en claro
     * @param hasher algoritmo de hash
     * @param ahora instante actual
     * @return {@code true} si puede ingresar
     */
    public boolean autenticar(String contrasena, PasswordHasher hasher, Instant ahora) {
        Credencial.Verificacion verificacion = credencial.verificar(contrasena, hasher, ahora);
        credencial = verificacion.credencial();
        return verificacion.exitosa();
    }

    /**
     * Identificador interno.
     *
     * @return UUID del operador
     */
    public UUID getId() {
        return id;
    }

    /**
     * Nombre de usuario.
     *
     * @return usuario
     */
    public String getUsuario() {
        return usuario;
    }

    /**
     * Credencial de acceso.
     *
     * @return credencial
     */
    public Credencial getCredencial() {
        return credencial;
    }

    /**
     * Version para concurrencia optimista.
     *
     * @return version
     */
    public long getVersion() {
        return version;
    }
}
