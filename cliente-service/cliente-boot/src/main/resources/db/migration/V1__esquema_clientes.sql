-- Esquema de cliente-service. Persona y Cliente usan herencia JOINED: Persona tiene la PK y Cliente la hereda.
-- La PK interna (BIGINT por secuencia) nunca se expone; la API usa cliente_id (UUID).

CREATE SEQUENCE persona_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE persona (
    id             BIGINT       NOT NULL,
    nombre         VARCHAR(120) NOT NULL,
    genero         VARCHAR(20)  NOT NULL,
    edad           INTEGER      NOT NULL,
    identificacion VARCHAR(13)  NOT NULL,
    direccion      VARCHAR(200) NOT NULL,
    telefono       VARCHAR(16)  NOT NULL,
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_persona PRIMARY KEY (id),
    CONSTRAINT uk_persona_identificacion UNIQUE (identificacion),
    CONSTRAINT ck_persona_genero CHECK (genero IN ('MASCULINO', 'FEMENINO', 'OTRO')),
    CONSTRAINT ck_persona_edad CHECK (edad BETWEEN 18 AND 120),
    CONSTRAINT ck_persona_identificacion CHECK (identificacion ~ '^[0-9]{10}([0-9]{3})?$'),
    CONSTRAINT ck_persona_telefono CHECK (telefono ~ '^\+?[0-9]{7,15}$')
);

CREATE TABLE cliente (
    persona_id        BIGINT       NOT NULL,
    cliente_id        UUID         NOT NULL,
    contrasena        VARCHAR(100) NOT NULL,
    estado            BOOLEAN      NOT NULL DEFAULT TRUE,
    intentos_fallidos INTEGER      NOT NULL DEFAULT 0,
    bloqueado_hasta   TIMESTAMPTZ,
    creado_en         TIMESTAMPTZ  NOT NULL,
    actualizado_en    TIMESTAMPTZ  NOT NULL,
    eliminado_en      TIMESTAMPTZ,
    CONSTRAINT pk_cliente PRIMARY KEY (persona_id),
    CONSTRAINT fk_cliente_persona FOREIGN KEY (persona_id) REFERENCES persona (id),
    CONSTRAINT uk_cliente_cliente_id UNIQUE (cliente_id),
    CONSTRAINT ck_cliente_intentos CHECK (intentos_fallidos >= 0)
);

-- Listado de clientes vigentes ordenado por nombre
CREATE INDEX ix_persona_nombre ON persona (nombre, id);
CREATE INDEX ix_cliente_vigentes ON cliente (persona_id) WHERE eliminado_en IS NULL;

CREATE TABLE operador (
    id                UUID         NOT NULL,
    usuario           VARCHAR(50)  NOT NULL,
    contrasena        VARCHAR(100) NOT NULL,
    intentos_fallidos INTEGER      NOT NULL DEFAULT 0,
    bloqueado_hasta   TIMESTAMPTZ,
    version           BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_operador PRIMARY KEY (id),
    CONSTRAINT uk_operador_usuario UNIQUE (usuario)
);

-- Transactional Outbox: el evento se escribe en la misma transaccion que el cambio del cliente.
CREATE TABLE outbox_evento (
    id           UUID         NOT NULL,
    agregado_id  UUID         NOT NULL,
    tipo         VARCHAR(100) NOT NULL,
    payload      JSONB        NOT NULL,
    creado_en    TIMESTAMPTZ  NOT NULL,
    publicado_en TIMESTAMPTZ,
    intentos     INTEGER      NOT NULL DEFAULT 0,
    CONSTRAINT pk_outbox_evento PRIMARY KEY (id)
);

-- Indices parciales: el relay solo recorre pendientes y la limpieza solo publicados
CREATE INDEX ix_outbox_pendientes ON outbox_evento (creado_en) WHERE publicado_en IS NULL;
CREATE INDEX ix_outbox_publicados ON outbox_evento (publicado_en) WHERE publicado_en IS NOT NULL;
