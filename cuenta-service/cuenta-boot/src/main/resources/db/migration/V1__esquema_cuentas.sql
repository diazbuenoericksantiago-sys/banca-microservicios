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
