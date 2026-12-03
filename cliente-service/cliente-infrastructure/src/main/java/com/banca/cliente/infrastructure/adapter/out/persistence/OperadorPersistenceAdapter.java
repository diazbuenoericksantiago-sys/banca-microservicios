package com.banca.cliente.infrastructure.adapter.out.persistence;

import com.banca.cliente.application.port.out.OperadorRepositoryPort;
import com.banca.cliente.domain.model.Credencial;
import com.banca.cliente.domain.model.IntentosAcceso;
import com.banca.cliente.domain.model.Operador;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Adaptador de persistencia de operadores sobre JPA. */
@Component
public class OperadorPersistenceAdapter implements OperadorRepositoryPort {

    private final OperadorJpaRepository repository;

    /**
     * Crea el adaptador.
     *
     * @param repository repositorio Spring Data
     */
    public OperadorPersistenceAdapter(OperadorJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Operador> buscarPorUsuario(String usuario) {
        return repository.findByUsuario(usuario).map(OperadorPersistenceAdapter::aDominio);
    }

    @Override
    public Operador guardar(Operador operador) {
        OperadorEntity entity = repository.findById(operador.getId()).orElseGet(() -> {
            OperadorEntity nueva = new OperadorEntity();
            nueva.setId(operador.getId());
            nueva.setUsuario(operador.getUsuario());
            return nueva;
        });
        entity.setContrasena(operador.getCredencial().hash());
        entity.setIntentosFallidos(operador.getCredencial().intentos().fallidos());
        entity.setBloqueadoHasta(operador.getCredencial().intentos().bloqueadoHasta());
        return aDominio(repository.saveAndFlush(entity));
    }

    private static Operador aDominio(OperadorEntity entity) {
        return Operador.reconstituir(
                entity.getId(),
                entity.getUsuario(),
                new Credencial(
                        entity.getContrasena(),
                        new IntentosAcceso(entity.getIntentosFallidos(), entity.getBloqueadoHasta())),
                entity.getVersion());
    }
}
