package com.banca.cliente.infrastructure.adapter.out.tx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

class SpringUnidadDeTrabajoTest {

    private final PlatformTransactionManager transacciones = mock(PlatformTransactionManager.class);
    private final SpringUnidadDeTrabajo unidad = new SpringUnidadDeTrabajo(transacciones);

    @Test
    void ejecutaEscriturasYLecturasConLaDefinicionAdecuada() {
        when(transacciones.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        AtomicBoolean ejecutado = new AtomicBoolean();

        assertThat(unidad.enTransaccion(() -> "escritura")).isEqualTo("escritura");
        assertThat(unidad.soloLectura(() -> "lectura")).isEqualTo("lectura");
        unidad.ejecutar(() -> ejecutado.set(true));

        ArgumentCaptor<TransactionDefinition> definiciones = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transacciones, org.mockito.Mockito.times(3)).getTransaction(definiciones.capture());
        assertThat(definiciones.getAllValues())
                .extracting(TransactionDefinition::isReadOnly)
                .containsExactly(false, true, false);
        assertThat(ejecutado).isTrue();
    }
}
