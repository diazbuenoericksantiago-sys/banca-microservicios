package com.banca.cuenta.infrastructure.adapter.in.rest;

import static com.banca.cuenta.infrastructure.TokensDePrueba.admin;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banca.cuenta.application.model.EstadoCuenta;
import com.banca.cuenta.application.port.in.GenerarReporteUseCase;
import com.banca.cuenta.domain.exception.ClienteNoEncontradoException;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.Dinero;
import com.banca.cuenta.domain.model.MovimientoId;
import com.banca.cuenta.domain.model.NumeroCuenta;
import com.banca.cuenta.domain.model.TipoCuenta;
import com.banca.cuenta.domain.model.TipoMovimiento;
import com.banca.cuenta.infrastructure.TokensDePrueba;
import com.banca.platform.config.ChassisSecurityAutoConfiguration;
import com.banca.platform.config.ChassisWebAutoConfiguration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = ReporteController.class)
@ImportAutoConfiguration({ChassisWebAutoConfiguration.class, ChassisSecurityAutoConfiguration.class})
@Import(RestDePrueba.class)
class ReporteControllerTest {

    private static final ClienteId MARIANELA = new ClienteId(UUID.randomUUID());
    private static final LocalDate INICIO = LocalDate.parse("2022-02-01");
    private static final LocalDate FIN = LocalDate.parse("2022-02-10");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private GenerarReporteUseCase generar;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registry) {
        registry.add("banca.chassis.security.jwt-public-key", TokensDePrueba::uriLlavePublica);
    }

    private static EstadoCuenta.MovimientoEstado movimiento(String instante, String valor, String saldo) {
        Dinero monto = Dinero.de(valor);
        return new EstadoCuenta.MovimientoEstado(
                MovimientoId.nuevo(),
                Instant.parse(instante),
                TipoMovimiento.de(monto),
                monto,
                Dinero.de(saldo),
                "Movimiento");
    }

    private static EstadoCuenta estado() {
        return new EstadoCuenta(
                MARIANELA,
                "Marianela Montalvo",
                INICIO,
                FIN,
                List.of(
                        new EstadoCuenta.CuentaEstado(
                                new NumeroCuenta("225487"),
                                TipoCuenta.CORRIENTE,
                                Dinero.de("100"),
                                Dinero.de("700"),
                                true,
                                Dinero.de("600"),
                                Dinero.CERO,
                                List.of(movimiento("2022-02-08T14:00:00Z", "600", "700"))),
                        new EstadoCuenta.CuentaEstado(
                                new NumeroCuenta("496825"),
                                TipoCuenta.AHORROS,
                                Dinero.de("540"),
                                Dinero.CERO,
                                true,
                                Dinero.CERO,
                                Dinero.de("540"),
                                List.of(movimiento("2022-02-11T02:00:00Z", "-540", "0")))));
    }

    private static MockHttpServletRequestBuilder reporte() {
        return get("/api/reportes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin())
                .param("cliente", MARIANELA.toString());
    }

    @Test
    void generaElEstadoDeCuentaAnidadoConElRangoDelEnunciado() throws Exception {
        when(generar.generar(MARIANELA, INICIO, FIN)).thenReturn(estado());

        mvc.perform(reporte().param("fecha", "2022-02-01,2022-02-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cliente").value("Marianela Montalvo"))
                .andExpect(jsonPath("$.fechaInicio").value("2022-02-01"))
                .andExpect(jsonPath("$.cuentas[0].numeroCuenta").value("225487"))
                .andExpect(jsonPath("$.cuentas[0].tipo").value("Corriente"))
                .andExpect(jsonPath("$.cuentas[0].totalCreditos").value(600.00))
                .andExpect(jsonPath("$.cuentas[0].movimientos[0].tipo").value("DEPOSITO"))
                .andExpect(jsonPath("$.cuentas[1].totalDebitos").value(540.00));
    }

    @Test
    void elFormatoPlanoDevuelveFilasDelMasRecienteAlMasAntiguoConLaFechaLocal() throws Exception {
        when(generar.generar(MARIANELA, INICIO, FIN)).thenReturn(estado());

        mvc.perform(reporte()
                        .param("fechaInicio", "2022-02-01")
                        .param("fechaFin", "2022-02-10")
                        .param("formato", "plano"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].numeroCuenta").value("496825"))
                .andExpect(jsonPath("$[0].fecha").value("2022-02-10"))
                .andExpect(jsonPath("$[0].movimiento").value(-540.00))
                .andExpect(jsonPath("$[0].saldoDisponible").value(0.00))
                .andExpect(jsonPath("$[1].cliente").value("Marianela Montalvo"))
                .andExpect(jsonPath("$[1].tipo").value("Corriente"))
                .andExpect(jsonPath("$[1].saldoInicial").value(100.00))
                .andExpect(jsonPath("$[1].estado").value(true));
    }

    @Test
    void unSoloDiaEsUnRangoDeUnDia() throws Exception {
        when(generar.generar(any(), any(), any())).thenReturn(estado());

        mvc.perform(reporte().param("fecha", "2022-02-10")).andExpect(status().isOk());

        verify(generar).generar(MARIANELA, FIN, FIN);
    }

    @Test
    void unClienteAjenoResponde404() throws Exception {
        when(generar.generar(any(), any(), any())).thenThrow(new ClienteNoEncontradoException());

        mvc.perform(reporte().param("fecha", "2022-02-01,2022-02-10")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            nullValues = "-",
            value = {
                "-|-|-|-",
                "2022-02-01,2022-02-10|2022-02-01|-|-",
                "2022-02-30|-|-|-",
                "2022-02-01;DROP TABLE cuenta|-|-|-",
                "-|2022-02-01|-|-",
                "-|-|2022-02-10|-",
                "2022-02-01,2022-02-10|-|-|xml"
            })
    void rechazaPeriodosOFormatosInvalidos(String fecha, String fechaInicio, String fechaFin, String formato)
            throws Exception {
        MockHttpServletRequestBuilder peticion = reporte();
        agregar(peticion, "fecha", fecha);
        agregar(peticion, "fechaInicio", fechaInicio);
        agregar(peticion, "fechaFin", fechaFin);
        agregar(peticion, "formato", formato);

        mvc.perform(peticion).andExpect(status().isBadRequest());

        verifyNoInteractions(generar);
    }

    @Test
    void elClienteDebeSerUnIdentificadorValido() throws Exception {
        mvc.perform(get("/api/reportes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin())
                        .param("cliente", "1' OR '1'='1")
                        .param("fecha", "2022-02-01,2022-02-10"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/reportes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin())
                        .param("fecha", "2022-02-01,2022-02-10")
                        .param("formato", "plano"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(generar);
    }

    private static void agregar(MockHttpServletRequestBuilder peticion, String nombre, String valor) {
        if (valor != null) {
            peticion.param(nombre, valor);
        }
    }
}
