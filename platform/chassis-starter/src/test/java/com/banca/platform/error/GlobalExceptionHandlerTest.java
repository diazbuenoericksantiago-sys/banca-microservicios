package com.banca.platform.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class GlobalExceptionHandlerTest {

    record Peticion(@NotBlank String nombre, @Size(max = 3) String codigo) {}

    @RestController
    static class PruebaController {

        private final Validator validator =
                Validation.buildDefaultValidatorFactory().getValidator();

        @PostMapping("/cuerpo")
        String cuerpo(@jakarta.validation.Valid @RequestBody Peticion peticion) {
            return "ok";
        }

        @GetMapping("/parametro")
        String parametro(@RequestParam String requerido) {
            return requerido;
        }

        @GetMapping("/encabezado")
        String encabezado(@RequestHeader("Idempotency-Key") String key) {
            return key;
        }

        @GetMapping("/numero")
        int numero(@RequestParam int valor) {
            return valor;
        }

        @GetMapping("/minimo/{id}")
        int minimo(@PathVariable @Min(1) int id) {
            return id;
        }

        @GetMapping("/restriccion")
        String restriccion() {
            throw new ConstraintViolationException(validator.validate(new Peticion(" ", "abcd")));
        }

        @GetMapping("/orden")
        String orden() {
            throw new SolicitudInvalidaException(ErrorCodes.SOLICITUD_INVALIDA, "Ordenamiento no permitido");
        }

        @GetMapping("/denegado")
        String denegado() {
            throw new AccessDeniedException("no");
        }

        @GetMapping("/falla")
        String falla() {
            throw new IllegalStateException("detalle interno que no debe filtrarse");
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new PruebaController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void validacionDelCuerpoDevuelve400ConLosCamposSinReflejarValores() throws Exception {
        mvc.perform(post("/cuerpo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\",\"codigo\":\"<script>\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.VALIDACION))
                .andExpect(jsonPath("$.errors[0].campo").value("codigo"))
                .andExpect(jsonPath("$.errors[1].campo").value("nombre"))
                .andExpect(jsonPath("$.detail").value("Uno o mas campos no cumplen las reglas de validacion"));
    }

    @Test
    void cuerpoMalformadoOConCamposDesconocidosDevuelve400() throws Exception {
        mvc.perform(post("/cuerpo").contentType(MediaType.APPLICATION_JSON).content("{malformado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.SOLICITUD_INVALIDA));
    }

    @Test
    void parametroYEncabezadoObligatoriosDevuelven400() throws Exception {
        mvc.perform(get("/parametro"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].campo").value("requerido"));
        mvc.perform(get("/encabezado"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].campo").value("Idempotency-Key"));
    }

    @Test
    void tipoIncorrectoDevuelve400SinReflejarElValor() throws Exception {
        mvc.perform(get("/numero").param("valor", "' OR 1=1 --"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].campo").value("valor"))
                .andExpect(jsonPath("$.errors[0].mensaje").value("tiene un formato invalido"));
    }

    @Test
    void validacionDeParametrosDeMetodoDevuelve400() throws Exception {
        mvc.perform(get("/minimo/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.VALIDACION))
                .andExpect(jsonPath("$.errors[0].campo").value("id"));
    }

    @Test
    void violacionDeRestriccionesDevuelve400() throws Exception {
        mvc.perform(get("/restriccion"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].campo").value("codigo"))
                .andExpect(jsonPath("$.errors[1].campo").value("nombre"));
    }

    @Test
    void solicitudInvalidaDelChassisDevuelve400ConSuCodigo() throws Exception {
        mvc.perform(get("/orden"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCodes.SOLICITUD_INVALIDA));
    }

    @Test
    void metodoYTipoDeContenidoNoSoportadosDevuelven405Y415() throws Exception {
        mvc.perform(put("/cuerpo").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value(ErrorCodes.METODO_NO_PERMITIDO));
        mvc.perform(post("/cuerpo").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value(ErrorCodes.TIPO_CONTENIDO_NO_SOPORTADO));
    }

    @Test
    void accesoDenegadoDevuelve403() throws Exception {
        mvc.perform(get("/denegado"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCodes.ACCESO_DENEGADO));
    }

    @Test
    void errorInesperadoDevuelve500SinDetallesInternosYConCorrelacion() throws Exception {
        MDC.put(ProblemDetails.MDC_CORRELATION_ID, "3f2b8c1e-7d4a-4f6b-9c2d-1a2b3c4d5e6f");
        try {
            mvc.perform(get("/falla"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value(ErrorCodes.ERROR_INTERNO))
                    .andExpect(jsonPath("$.correlationId").value("3f2b8c1e-7d4a-4f6b-9c2d-1a2b3c4d5e6f"))
                    .andExpect(jsonPath("$.detail")
                            .value("Ocurrio un error inesperado. Use el correlationId para soporte"));
        } finally {
            MDC.clear();
        }
    }

    @Test
    void recursoInexistenteDevuelve404() {
        ProblemDetail problem = new GlobalExceptionHandler().handleNoResource(mock(NoResourceFoundException.class));

        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getProperties()).containsEntry(ProblemDetails.CODE, ErrorCodes.NO_ENCONTRADO);
    }
}
