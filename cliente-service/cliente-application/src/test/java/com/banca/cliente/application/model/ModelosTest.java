package com.banca.cliente.application.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banca.cliente.application.command.ActualizarClienteCommand;
import com.banca.cliente.application.command.CrearClienteCommand;
import com.banca.cliente.domain.model.DatosPersona;
import com.banca.cliente.domain.model.Genero;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.Telefono;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModelosTest {

    @Test
    void laPaginaCalculaElTotalDePaginasYTransformaSuContenido() {
        List<Integer> mutable = new ArrayList<>(List.of(1, 2, 3));
        Pagina<Integer> pagina = new Pagina<>(mutable, 0, 2, 3);
        mutable.clear();

        assertThat(pagina.contenido()).containsExactly(1, 2, 3);
        assertThat(pagina.totalPaginas()).isEqualTo(2);
        assertThat(pagina.map(String::valueOf).contenido()).containsExactly("1", "2", "3");
        assertThat(new Pagina<>(List.of(), 0, 0, 0).totalPaginas()).isZero();
    }

    @Test
    void laSolicitudDePaginaValidaSusLimites() {
        assertThat(new SolicitudPagina(0, 1, "nombre", true).tamano()).isEqualTo(1);
        assertThatThrownBy(() -> new SolicitudPagina(-1, 10, "nombre", true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SolicitudPagina(0, 0, "nombre", true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ningunModeloExponeSecretosAlImprimirse() {
        DatosPersona persona = new DatosPersona(
                "Jose Lema",
                Genero.MASCULINO,
                35,
                new Identificacion("1000000001"),
                "Otavalo sn y principal",
                new Telefono("098254785"));

        assertThat(new Credenciales("1000000001", "1234").toString()).doesNotContain("1000000001", "1234");
        assertThat(new TokenEmitido("eyJhbGciOi", 900, Rol.CLIENTE).toString()).doesNotContain("eyJ");
        assertThat(new CrearClienteCommand(persona, "1234", true).toString()).doesNotContain("1234", "1000000001");
        assertThat(new ActualizarClienteCommand(null, null, null, null, null, null, "5678").toString())
                .doesNotContain("5678");
        assertThat(new ActualizarClienteCommand(null, null, null, null, null, null, null).toString())
                .contains("sin cambio");
    }
}
