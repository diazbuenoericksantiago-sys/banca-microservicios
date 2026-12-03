# 0004. Herencia JPA JOINED para Persona y Cliente

Estado: aceptada

## Contexto

El enunciado pide que Persona maneje su clave primaria y que Cliente herede de Persona.

## Decisión

`@Inheritance(JOINED)`: la tabla `persona` tiene la PK (secuencia) y `cliente` la reutiliza como PK y FK. El `clienteId` público es un UUID distinto de la PK.

## Alternativas consideradas

`@MappedSuperclass` (más simple, pero Persona no tendría PK propia). `SINGLE_TABLE` (solo conviene con varios subtipos).

## Consecuencias

Un JOIN al leer un cliente, a costo despreciable por PK. Cumple el enunciado literalmente y deja espacio a otros subtipos de Persona.
