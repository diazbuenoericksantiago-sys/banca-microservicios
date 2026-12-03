-- =============================================================================
-- BaseDatos.sql - esquema y datos de los casos de uso de banca-microservicios
--
-- ARCHIVO GENERADO por scripts/db/generate-basedatos.sh a partir de las migraciones
-- Flyway de cada servicio y de db/semilla/*.sql. No editar a mano.
--
-- Uso (PostgreSQL 16, con un rol que pueda crear bases):
--   psql -h localhost -U postgres -f db/BaseDatos.sql
--
-- Con docker compose no hace falta ejecutarlo: cada servicio crea su esquema con Flyway
-- al arrancar y la coleccion Postman crea los datos de los casos de uso por la API.
-- Para levantar los servicios sobre una base cargada con este script, arrancarlos con
-- SPRING_FLYWAY_BASELINE_ON_MIGRATE=true (Flyway toma la version 1 como linea base).
--
-- Una base de datos por microservicio (sin claves foraneas entre ellas): cuentas_db
-- conoce a los clientes por cliente_snapshot, que en ejecucion se alimenta por eventos.
-- El usuario administrador (operador) no se incluye: cliente-service lo crea al arrancar.
-- =============================================================================

\set ON_ERROR_STOP on

SELECT 'CREATE DATABASE clientes_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'clientes_db')\gexec
SELECT 'CREATE DATABASE cuentas_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'cuentas_db')\gexec

-- =============================================================================
-- clientes_db (cliente-service)
-- =============================================================================
\connect clientes_db

BEGIN;

-- ---- cliente-service/cliente-boot/src/main/resources/db/migration/V1__esquema_clientes.sql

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

-- ---- db/semilla/clientes.sql

-- Datos de los casos de uso 1 a 3 del enunciado (clientes_db).
-- Contrasenas 1234, 5678 y 1245 en bcrypt (DelegatingPasswordEncoder); nunca se guardan en claro.
-- Las identificaciones son ficticias: el enunciado no las da y el modelo las exige (10 digitos).
-- Los ids salen de la secuencia, asi el optimizador pooled de Hibernate nunca reutiliza uno.

WITH p AS (
    INSERT INTO persona (id, nombre, genero, edad, identificacion, direccion, telefono)
    VALUES (nextval('persona_seq'), 'Jose Lema', 'MASCULINO', 35, '1000000001', 'Otavalo sn y principal', '098254785')
    RETURNING id)
INSERT INTO cliente (persona_id, cliente_id, contrasena, estado, creado_en, actualizado_en)
SELECT id, '11111111-1111-4111-8111-111111111111',
       '{bcrypt}$2a$10$V9SK5fGIiF30GqKxLiGnH.lTxV2l.vP8QDctUJRQUjWVN7wGbgeha', TRUE,
       TIMESTAMPTZ '2022-02-01 09:00:00-05', TIMESTAMPTZ '2022-02-01 09:00:00-05'
FROM p;

WITH p AS (
    INSERT INTO persona (id, nombre, genero, edad, identificacion, direccion, telefono)
    VALUES (nextval('persona_seq'), 'Marianela Montalvo', 'FEMENINO', 30, '1000000002', 'Amazonas y NNUU', '097548965')
    RETURNING id)
INSERT INTO cliente (persona_id, cliente_id, contrasena, estado, creado_en, actualizado_en)
SELECT id, '22222222-2222-4222-8222-222222222222',
       '{bcrypt}$2a$10$aOUNIx3Qf3oe2i2nWhQStOOCsGVwkXmEjgj18MtBQX9Cx/DLiD1YK', TRUE,
       TIMESTAMPTZ '2022-02-01 09:05:00-05', TIMESTAMPTZ '2022-02-01 09:05:00-05'
FROM p;

WITH p AS (
    INSERT INTO persona (id, nombre, genero, edad, identificacion, direccion, telefono)
    VALUES (nextval('persona_seq'), 'Juan Osorio', 'MASCULINO', 40, '1000000003', '13 junio y Equinoccial', '098874587')
    RETURNING id)
INSERT INTO cliente (persona_id, cliente_id, contrasena, estado, creado_en, actualizado_en)
SELECT id, '33333333-3333-4333-8333-333333333333',
       '{bcrypt}$2a$10$81HN052bga1LmuwEav.pV.rO3YXdqJ4JUkgy4cztjxy7z8Opkyr1G', TRUE,
       TIMESTAMPTZ '2022-02-01 09:10:00-05', TIMESTAMPTZ '2022-02-01 09:10:00-05'
FROM p;

COMMIT;

-- =============================================================================
-- cuentas_db (cuenta-service)
-- =============================================================================
\connect cuentas_db

BEGIN;

-- ---- cuenta-service/cuenta-boot/src/main/resources/db/migration/V1__esquema_cuentas.sql

-- Esquema de cuenta-service (base cuentas_db).
-- Las reglas de negocio viven en el dominio; las restricciones de esta base son una segunda linea de defensa:
-- ningun error de programacion puede dejar un saldo negativo ni un movimiento con signo incoherente.

CREATE SEQUENCE cuenta_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE movimiento_seq START WITH 1 INCREMENT BY 50;

-- Copia local de los clientes, alimentada por eventos (sin llamadas sincronas a cliente-service).
CREATE TABLE cliente_snapshot (
    cliente_id      UUID         PRIMARY KEY,
    nombre          VARCHAR(120) NOT NULL,
    estado          BOOLEAN      NOT NULL,
    eliminado       BOOLEAN      NOT NULL,
    version_cliente BIGINT       NOT NULL,
    actualizado_en  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_cliente_snapshot_version CHECK (version_cliente >= 0)
);

CREATE TABLE cuenta (
    id               BIGINT        PRIMARY KEY,
    numero_cuenta    VARCHAR(20)   NOT NULL,
    tipo             VARCHAR(20)   NOT NULL,
    saldo_inicial    NUMERIC(19,2) NOT NULL,
    saldo_disponible NUMERIC(19,2) NOT NULL,
    estado           BOOLEAN       NOT NULL,
    cliente_id       UUID          NOT NULL,
    creado_en        TIMESTAMPTZ   NOT NULL,
    actualizado_en   TIMESTAMPTZ   NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_cuenta_numero UNIQUE (numero_cuenta),
    CONSTRAINT fk_cuenta_cliente FOREIGN KEY (cliente_id) REFERENCES cliente_snapshot (cliente_id),
    CONSTRAINT ck_cuenta_numero CHECK (numero_cuenta ~ '^[0-9]{6,20}$'),
    CONSTRAINT ck_cuenta_tipo CHECK (tipo IN ('AHORROS', 'CORRIENTE')),
    CONSTRAINT ck_cuenta_saldo_inicial CHECK (saldo_inicial >= 0),
    CONSTRAINT ck_cuenta_saldo_disponible CHECK (saldo_disponible >= 0)
);

-- Cuentas de un cliente (listados y reporte)
CREATE INDEX ix_cuenta_cliente ON cuenta (cliente_id, numero_cuenta);

CREATE TABLE movimiento (
    id            BIGINT        PRIMARY KEY,
    movimiento_id UUID          NOT NULL,
    cuenta_id     BIGINT        NOT NULL,
    fecha         TIMESTAMPTZ   NOT NULL,
    tipo          VARCHAR(10)   NOT NULL,
    valor         NUMERIC(19,2) NOT NULL,
    saldo         NUMERIC(19,2) NOT NULL,
    descripcion   VARCHAR(200),
    reverso_de    UUID,
    CONSTRAINT uk_movimiento_id UNIQUE (movimiento_id),
    -- Un movimiento admite un unico reverso, aunque dos peticiones lleguen a la vez
    CONSTRAINT uk_movimiento_reverso UNIQUE (reverso_de),
    CONSTRAINT fk_movimiento_cuenta FOREIGN KEY (cuenta_id) REFERENCES cuenta (id),
    CONSTRAINT fk_movimiento_reverso FOREIGN KEY (reverso_de) REFERENCES movimiento (movimiento_id),
    CONSTRAINT ck_movimiento_signo CHECK ((tipo = 'DEPOSITO' AND valor > 0) OR (tipo = 'RETIRO' AND valor < 0)),
    CONSTRAINT ck_movimiento_saldo CHECK (saldo >= 0)
);

-- Movimientos de una cuenta por fecha (consulta y reporte F4)
CREATE INDEX ix_movimiento_cuenta_fecha ON movimiento (cuenta_id, fecha);
-- Listado general ordenado por fecha descendente
CREATE INDEX ix_movimiento_fecha ON movimiento (fecha DESC, id DESC);

-- Claves de idempotencia de POST /movimientos, por usuario. Se purgan despues de 24 h.
CREATE TABLE idempotencia (
    sujeto        VARCHAR(64) NOT NULL,
    clave         UUID        NOT NULL,
    huella        VARCHAR(64) NOT NULL,
    movimiento_id UUID        NOT NULL,
    creado_en     TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_idempotencia PRIMARY KEY (sujeto, clave)
);

CREATE INDEX ix_idempotencia_creado ON idempotencia (creado_en);

-- Eventos ya aplicados (consumidor idempotente). Se purgan despues de 7 dias.
CREATE TABLE evento_procesado (
    evento_id    UUID        PRIMARY KEY,
    procesado_en TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_evento_procesado_fecha ON evento_procesado (procesado_en);

-- ---- db/semilla/cuentas.sql

-- Datos de los casos de uso 2 a 5 del enunciado (cuentas_db).
-- El snapshot de clientes lo alimentan normalmente los eventos de cliente-service; aqui se carga directo
-- con la misma version (0) que tienen los clientes en clientes_db.

INSERT INTO cliente_snapshot (cliente_id, nombre, estado, eliminado, version_cliente, actualizado_en) VALUES
    ('11111111-1111-4111-8111-111111111111', 'Jose Lema',          TRUE, FALSE, 0, TIMESTAMPTZ '2022-02-01 09:00:00-05'),
    ('22222222-2222-4222-8222-222222222222', 'Marianela Montalvo', TRUE, FALSE, 0, TIMESTAMPTZ '2022-02-01 09:05:00-05'),
    ('33333333-3333-4333-8333-333333333333', 'Juan Osorio',        TRUE, FALSE, 0, TIMESTAMPTZ '2022-02-01 09:10:00-05');

-- Casos 2 y 3. saldo_disponible ya refleja los movimientos del caso 4.
INSERT INTO cuenta (id, numero_cuenta, tipo, saldo_inicial, saldo_disponible, estado, cliente_id, creado_en, actualizado_en) VALUES
    (nextval('cuenta_seq'), '478758', 'AHORROS',   2000.00, 1425.00, TRUE, '11111111-1111-4111-8111-111111111111',
        TIMESTAMPTZ '2022-02-01 10:00:00-05', TIMESTAMPTZ '2022-02-08 11:00:00-05'),
    (nextval('cuenta_seq'), '225487', 'CORRIENTE',  100.00,  700.00, TRUE, '22222222-2222-4222-8222-222222222222',
        TIMESTAMPTZ '2022-02-01 10:05:00-05', TIMESTAMPTZ '2022-02-10 09:30:00-05'),
    (nextval('cuenta_seq'), '495878', 'AHORROS',      0.00,  150.00, TRUE, '33333333-3333-4333-8333-333333333333',
        TIMESTAMPTZ '2022-02-01 10:10:00-05', TIMESTAMPTZ '2022-02-10 12:15:00-05'),
    (nextval('cuenta_seq'), '496825', 'AHORROS',    540.00,    0.00, TRUE, '22222222-2222-4222-8222-222222222222',
        TIMESTAMPTZ '2022-02-01 10:15:00-05', TIMESTAMPTZ '2022-02-08 16:45:00-05'),
    (nextval('cuenta_seq'), '585545', 'CORRIENTE', 1000.00, 1000.00, TRUE, '11111111-1111-4111-8111-111111111111',
        TIMESTAMPTZ '2022-02-02 10:00:00-05', TIMESTAMPTZ '2022-02-02 10:00:00-05');

-- Caso 4. Fechas en la zona del banco (America/Guayaquil, UTC-5): el reporte del caso 5
-- (GET /api/reportes?fecha=2022-02-01,2022-02-10&cliente=22222222-...) devuelve las filas del ejemplo.
INSERT INTO movimiento (id, movimiento_id, cuenta_id, fecha, tipo, valor, saldo, descripcion)
SELECT nextval('movimiento_seq'), m.movimiento_id, c.id, m.fecha, m.tipo, m.valor, m.saldo, m.descripcion
FROM (VALUES
        ('aaaaaaaa-0000-4000-8000-000000000001'::uuid, '478758', TIMESTAMPTZ '2022-02-08 11:00:00-05', 'RETIRO',   -575.00, 1425.00, 'Retiro de 575'),
        ('aaaaaaaa-0000-4000-8000-000000000002'::uuid, '225487', TIMESTAMPTZ '2022-02-10 09:30:00-05', 'DEPOSITO',  600.00,  700.00, 'Deposito de 600'),
        ('aaaaaaaa-0000-4000-8000-000000000003'::uuid, '495878', TIMESTAMPTZ '2022-02-10 12:15:00-05', 'DEPOSITO',  150.00,  150.00, 'Deposito de 150'),
        ('aaaaaaaa-0000-4000-8000-000000000004'::uuid, '496825', TIMESTAMPTZ '2022-02-08 16:45:00-05', 'RETIRO',   -540.00,    0.00, 'Retiro de 540'))
     AS m (movimiento_id, numero_cuenta, fecha, tipo, valor, saldo, descripcion)
JOIN cuenta c ON c.numero_cuenta = m.numero_cuenta
ORDER BY m.fecha;

COMMIT;
