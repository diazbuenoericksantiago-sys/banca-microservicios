# 0011. TLS en todos los saltos, JWE opcional y enmascaramiento

Estado: aceptada

## Contexto

Se pidió encriptar las peticiones y enmascarar los datos sensibles.

## Decisión

TLS en el gateway, hacia Postgres (`verify-full`) y hacia Kafka, con certificados de una CA local generada en el primer arranque. Opcionalmente, el payload va cifrado con JWE (RSA-OAEP-256 + A256GCM) en ambos sentidos. La identificación, el teléfono y los tokens se enmascaran en las respuestas, en `toString()` y en los logs.

## Alternativas consideradas

Solo TLS (suficiente en la mayoría de los casos; el JWE agrega protección extremo a extremo frente a proxies que terminan TLS).

## Consecuencias

El JWE está apagado por defecto para que la API se pueda probar con Postman. El enmascaramiento en tres capas tolera un descuido en una de ellas.
