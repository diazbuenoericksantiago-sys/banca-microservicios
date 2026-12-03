package com.banca.cliente.infrastructure.adapter.out.tx;

import com.banca.cliente.application.port.out.UnidadDeTrabajoPort;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Unidad de trabajo sobre las transacciones de Spring. Las de solo lectura habilitan el ruteo a replicas. */
@Component
public class SpringUnidadDeTrabajo implements UnidadDeTrabajoPort {

    private final TransactionTemplate escritura;
    private final TransactionTemplate lectura;

    /**
     * Crea la unidad de trabajo.
     *
     * @param transactionManager administrador de transacciones
     */
    public SpringUnidadDeTrabajo(PlatformTransactionManager transactionManager) {
        this.escritura = new TransactionTemplate(transactionManager);
        this.lectura = new TransactionTemplate(transactionManager);
        this.lectura.setReadOnly(true);
    }

    @Override
    public <T> T enTransaccion(Supplier<T> trabajo) {
        return escritura.execute(estado -> trabajo.get());
    }

    @Override
    public <T> T soloLectura(Supplier<T> trabajo) {
        return lectura.execute(estado -> trabajo.get());
    }
}
