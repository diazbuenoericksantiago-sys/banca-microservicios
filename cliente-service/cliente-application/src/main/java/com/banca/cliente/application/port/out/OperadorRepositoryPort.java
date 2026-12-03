package com.banca.cliente.application.port.out;

import com.banca.cliente.domain.model.Operador;
import java.util.Optional;

/** Persistencia de operadores internos. */
public interface OperadorRepositoryPort {

    /**
     * Busca un operador por su usuario.
     *
     * @param usuario nombre de usuario
     * @return operador, si existe
     */
    Optional<Operador> buscarPorUsuario(String usuario);

    /**
     * Guarda el operador.
     *
     * @param operador operador nuevo o modificado
     * @return operador almacenado
     */
    Operador guardar(Operador operador);
}
