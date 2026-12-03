# 0001. Arquitectura hexagonal en módulos Maven

Estado: aceptada

## Contexto

El enunciado valora Clean Architecture y patrones. Ambos servicios tienen reglas de negocio reales (saldo, idempotencia, propiedad, bloqueo por intentos) que deben poder probarse sin base de datos ni framework.

## Decisión

Cada servicio se divide en cuatro módulos: `domain` (Java puro), `application` (casos de uso y puertos, sin Spring), `infrastructure` (adaptadores) y `boot` (ensamblaje). Los casos de uso se registran como `@Bean` en `boot`. ArchUnit verifica las dependencias en cada build.

## Alternativas consideradas

Capas clásicas controller → service → repository (menos código, pero el dominio queda acoplado a JPA y Spring). Paquetes en un solo módulo (las reglas solo se cumplirían por disciplina).

## Consecuencias

Más clases y mapeos. A cambio, el compilador impide que el dominio importe JPA, las pruebas de dominio y aplicación corren en milisegundos, y cambiar un adaptador (Kafka, Postgres) no toca el negocio.
