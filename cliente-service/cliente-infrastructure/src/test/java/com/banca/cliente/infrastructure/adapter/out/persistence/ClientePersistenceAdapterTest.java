package com.banca.cliente.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.banca.cliente.application.model.Pagina;
import com.banca.cliente.application.model.SolicitudPagina;
import com.banca.cliente.domain.model.Cliente;
import com.banca.cliente.domain.model.DatosPersona;
import com.banca.cliente.domain.model.Genero;
import com.banca.cliente.domain.model.Identificacion;
import com.banca.cliente.domain.model.Telefono;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ClientePersistenceAdapterTest {

    private static final Instant AHORA = Instant.parse("2022-02-10T15:00:00Z");
    private static final Identificacion ID = new Identificacion("1000000001");

    @Mock
    private ClienteJpaRepository repository;

    private ClientePersistenceAdapter adapter;
    private Cliente jose;

    @BeforeEach
    void setUp() {
        adapter = new ClientePersistenceAdapter(repository, new ClientePersistenceMapperImpl());
        jose = Cliente.crear(
                new DatosPersona(
                        "Jose Lema", Genero.MASCULINO, 35, ID, "Otavalo sn y principal", new Telefono("098254785")),
                "{bcrypt}hash",
                true,
                AHORA);
    }

    private static ClienteEntity simularGuardado(ClienteEntity entity, long version) {
        entity.setId(10L);
        entity.setVersion(version);
        return entity;
    }

    @Test
    void guardaUnClienteNuevoCopiandoTodosSusDatos() {
        when(repository.findByClienteId(jose.getClienteId().valor())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(i -> simularGuardado(i.getArgument(0), 0));

        Cliente guardado = adapter.guardar(jose);

        ArgumentCaptor<ClienteEntity> entity = ArgumentCaptor.forClass(ClienteEntity.class);
        verify(repository).saveAndFlush(entity.capture());
        ClienteEntity fila = entity.getValue();
        assertThat(fila.getClienteId()).isEqualTo(jose.getClienteId().valor());
        assertThat(fila.getNombre()).isEqualTo("Jose Lema");
        assertThat(fila.getGenero()).isEqualTo(Genero.MASCULINO);
        assertThat(fila.getEdad()).isEqualTo(35);
        assertThat(fila.getIdentificacion()).isEqualTo("1000000001");
        assertThat(fila.getDireccion()).isEqualTo("Otavalo sn y principal");
        assertThat(fila.getTelefono()).isEqualTo("098254785");
        assertThat(fila.getContrasena()).isEqualTo("{bcrypt}hash");
        assertThat(fila.isEstado()).isTrue();
        assertThat(fila.getIntentosFallidos()).isZero();
        assertThat(fila.getBloqueadoHasta()).isNull();
        assertThat(fila.getCreadoEn()).isEqualTo(AHORA);
        assertThat(fila.getActualizadoEn()).isEqualTo(AHORA);
        assertThat(fila.getEliminadoEn()).isNull();
        assertThat(guardado.getClienteId()).isEqualTo(jose.getClienteId());
        assertThat(guardado.getAuditoria().version()).isZero();
    }

    @Test
    void actualizaLaEntidadAdministradaSinTocarLaLlaveNiLaVersion() {
        ClienteEntity existente = new ClienteEntity();
        existente.setId(10L);
        existente.setVersion(3L);
        when(repository.findByClienteId(jose.getClienteId().valor())).thenReturn(Optional.of(existente));
        when(repository.saveAndFlush(existente)).thenAnswer(i -> simularGuardado(existente, 4));
        jose.eliminar(AHORA.plusSeconds(5));

        Cliente guardado = adapter.guardar(jose);

        assertThat(existente.getId()).isEqualTo(10L);
        assertThat(existente.getEliminadoEn()).isEqualTo(AHORA.plusSeconds(5));
        assertThat(guardado.estaEliminado()).isTrue();
        assertThat(guardado.getAuditoria().version()).isEqualTo(4);
    }

    @Test
    void buscaPorIdentificadorEIdentificacion() {
        ClienteEntity entity = new ClienteEntity();
        new ClientePersistenceMapperImpl().copiar(jose, entity);
        entity.setVersion(2L);
        when(repository.findByClienteId(jose.getClienteId().valor())).thenReturn(Optional.of(entity));
        when(repository.findByIdentificacion("1000000001")).thenReturn(Optional.of(entity));
        when(repository.existsByIdentificacion("1000000001")).thenReturn(true);

        assertThat(adapter.buscarPorId(jose.getClienteId()))
                .get()
                .extracting(Cliente::datosPersona)
                .isEqualTo(jose.datosPersona());
        assertThat(adapter.buscarPorIdentificacion(ID)).isPresent();
        assertThat(adapter.existePorIdentificacion(ID)).isTrue();
    }

    @Test
    void listaSoloNoEliminadosConOrdenEstableYPropiedadDeListaBlanca() {
        ClienteEntity entity = new ClienteEntity();
        new ClientePersistenceMapperImpl().copiar(jose, entity);
        entity.setVersion(0L);
        when(repository.findByEliminadoEnIsNull(any())).thenReturn(new PageImpl<>(List.of(entity)));

        Pagina<Cliente> pagina = adapter.listar(new SolicitudPagina(0, 20, "creadoEn", false));
        adapter.listar(new SolicitudPagina(1, 5, "desconocido", true));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository, org.mockito.Mockito.times(2)).findByEliminadoEnIsNull(pageable.capture());
        assertThat(pageable.getAllValues().get(0).getSort())
                .isEqualTo(Sort.by(Sort.Direction.DESC, "creadoEn").and(Sort.by("id")));
        assertThat(pageable.getAllValues().get(1).getSort())
                .isEqualTo(Sort.by(Sort.Direction.ASC, "nombre").and(Sort.by("id")));
        assertThat(pagina.contenido()).hasSize(1);
        assertThat(pagina.totalElementos()).isEqualTo(1);
    }
}
