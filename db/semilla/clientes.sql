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
