# 0002. Java 21 y Spring Boot 4

Estado: aceptada

## Contexto

La solución debe aprovechar Java 21 y defenderse en la entrevista con un stack vigente.

## Decisión

Java 21 (LTS), compilado con `--release 21`, con Spring Boot 4.2 (Spring Framework 7, Spring Security 7, Hibernate 7 y Jackson 3). Se usan virtual threads, records, `sealed` + pattern matching en `switch` y `SequencedCollection`.

## Alternativas consideradas

Spring Boot 3.x, más documentado pero con soporte comercial más corto. Java 17, sin virtual threads.

## Consecuencias

Algunas librerías aún se adaptan a Jackson 3 y Boot 4 (Karate, logstash encoder); se fijaron versiones verificadas. Las excepciones `sealed` permiten un `switch` exhaustivo: un error de dominio nuevo sin mapeo HTTP no compila.
