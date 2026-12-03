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
