# 0003. Una base PostgreSQL por servicio, con Flyway

Estado: aceptada

## Contexto

Microservicios independientes no deben compartir tablas. Se necesita además un `BaseDatos.sql` entregable.

## Decisión

PostgreSQL 16 con una base por servicio (`clientes_db`, `cuentas_db`), en un solo servidor en local y en Aurora en AWS. Cada servicio migra su esquema con Flyway usando un usuario *owner*; en ejecución usa otro usuario que solo tiene DML. `BaseDatos.sql` se genera desde las migraciones.

## Alternativas consideradas

Un esquema compartido (acoplamiento). `ddl-auto` de Hibernate (sin control de versiones del esquema, y el usuario de la aplicación necesitaría DDL).

## Consecuencias

Los datos del cliente que necesita cuenta-service llegan por eventos (ver ADR 0005). La separación de usuarios limita el daño de una inyección: la aplicación no puede borrar tablas.
