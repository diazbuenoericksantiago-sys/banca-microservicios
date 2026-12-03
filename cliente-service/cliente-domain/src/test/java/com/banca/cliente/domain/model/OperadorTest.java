package com.banca.cliente.domain.model;

import static com.banca.cliente.domain.model.Fixtures.AHORA;
import static com.banca.cliente.domain.model.Fixtures.HASHER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cliente.domain.exception.DatoInvalidoException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class OperadorTest {

    @Test
    void seAutenticaYSeBloqueaComoUnCliente() {
        Operador operador = Operador.crear("admin", HASHER.hash("Adm1n-Segura"));

        assertThat(operador.autenticar("Adm1n-Segura", HASHER, AHORA)).isTrue();
        for (int i = 0; i < IntentosAcceso.MAX_FALLIDOS; i++) {
            operador.autenticar("x", HASHER, AHORA);
        }
        assertThat(operador.autenticar("Adm1n-Segura", HASHER, AHORA)).isFalse();
        assertThat(operador.getCredencial().intentos().bloqueado(AHORA)).isTrue();
    }

    @Test
    void seReconstituyeConSusDatos() {
        UUID id = UUID.randomUUID();

        Operador operador = Operador.reconstituir(id, "operador.1", Credencial.nueva("h"), 4);

        assertThat(operador.getId()).isEqualTo(id);
        assertThat(operador.getUsuario()).isEqualTo("operador.1");
        assertThat(operador.getVersion()).isEqualTo(4);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"1000000001", "ab", "Admin", "admin;--", "admin\n"})
    void elUsuarioDebeEmpezarConLetraParaNoConfundirseConUnaIdentificacion(String usuario) {
        assertThatThrownBy(() -> Operador.crear(usuario, "h")).isInstanceOf(DatoInvalidoException.class);
    }
}
