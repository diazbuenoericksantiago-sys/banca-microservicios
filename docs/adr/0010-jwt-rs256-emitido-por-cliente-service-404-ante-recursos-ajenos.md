# 0010. JWT RS256 emitido por cliente-service; 404 ante recursos ajenos

Estado: aceptada

## Contexto

Para cubrir IDOR hace falta saber quién llama. No se quería sumar un proveedor de identidad externo a una prueba local.

## Decisión

cliente-service autentica (bcrypt, bloqueo por intentos) y emite JWT RS256 de 15 min con `sub = clienteId` y roles. Ambos servicios son resource servers que validan con la llave pública, sin llamarse entre sí. La propiedad se verifica en la capa de aplicación, y lo ajeno responde 404.

## Alternativas consideradas

Keycloak o Cognito (lo correcto en producción; quedan como evolución). 403 ante recursos ajenos (confirma que el recurso existe).

## Consecuencias

cliente-service concentra la identidad. Cambiar a un IdP externo solo cambia el emisor: los resource servers ya validan `iss` y `aud`.
