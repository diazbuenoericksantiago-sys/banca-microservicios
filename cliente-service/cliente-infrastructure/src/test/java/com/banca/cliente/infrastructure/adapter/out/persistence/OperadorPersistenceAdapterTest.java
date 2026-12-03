package com.banca.cliente.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.banca.cliente.domain.model.Operador;
import com.banca.cliente.domain.port.PasswordHasher;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OperadorPersistenceAdapterTest {

    @Mock
    private OperadorJpaRepository repository;

    @InjectMocks
    private OperadorPersistenceAdapter adapter;

    private static OperadorEntity guardada(OperadorEntity entity) {
        entity.setVersion(entity.getVersion() == null ? 0L : entity.getVersion() + 1);
        return entity;
    }

    @Test
    void creaUnOperadorNuevo() {
        Operador admin = Operador.crear("admin", "{bcrypt}hash");
        when(repository.findById(admin.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(i -> guardada(i.getArgument(0)));

        Operador guardado = adapter.guardar(admin);

        assertThat(guardado.getId()).isEqualTo(admin.getId());
        assertThat(guardado.getUsuario()).isEqualTo("admin");
        assertThat(guardado.getCredencial().hash()).isEqualTo("{bcrypt}hash");
        assertThat(guardado.getVersion()).isZero();
    }

    @Test
    void actualizaLosIntentosDeUnOperadorExistenteYLoBuscaPorUsuario() {
        Operador admin = Operador.crear("admin", "{bcrypt}hash");
        admin.autenticar("x", org.mockito.Mockito.mock(PasswordHasher.class), Instant.EPOCH);
        OperadorEntity existente = new OperadorEntity();
        existente.setId(admin.getId());
        existente.setUsuario("admin");
        existente.setVersion(0L);
        when(repository.findById(admin.getId())).thenReturn(Optional.of(existente));
        when(repository.saveAndFlush(existente)).thenReturn(existente);
        when(repository.findByUsuario("admin")).thenReturn(Optional.of(existente));

        adapter.guardar(admin);

        assertThat(existente.getIntentosFallidos()).isEqualTo(1);
        assertThat(adapter.buscarPorUsuario("admin"))
                .get()
                .extracting(o -> o.getCredencial().intentos().fallidos())
                .isEqualTo(1);
    }
}
