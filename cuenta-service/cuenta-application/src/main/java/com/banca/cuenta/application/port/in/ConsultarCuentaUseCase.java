package com.banca.cuenta.application.port.in;

import com.banca.cuenta.application.model.CuentaResultado;
import com.banca.cuenta.application.model.Pagina;
import com.banca.cuenta.application.model.SolicitudPagina;
import com.banca.cuenta.domain.model.ClienteId;
import com.banca.cuenta.domain.model.NumeroCuenta;

/** Consultas de cuentas, restringidas al titular salvo para administradores. */
public interface ConsultarCuentaUseCase {

    /**
     * Obtiene una cuenta.
     *
     * @param numero numero de cuenta
     * @return cuenta
     */
    CuentaResultado obtener(NumeroCuenta numero);

    /**
     * Lista cuentas. Un cliente solo ve las propias, sin importar el filtro enviado.
     *
     * @param titular filtro por titular, o {@code null}
     * @param solicitud pagina y orden
     * @return pagina de cuentas
     */
    Pagina<CuentaResultado> listar(ClienteId titular, SolicitudPagina solicitud);
}
