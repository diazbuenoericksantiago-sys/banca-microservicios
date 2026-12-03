# 0009. Errores RFC 9457 y 422 para "Saldo no disponible"

Estado: aceptada

## Contexto

F3 pide definir la mejor manera de capturar y mostrar el error de saldo.

## Decisión

Todas las respuestas de error usan ProblemDetail (`application/problem+json`) con `code` estable y `correlationId`. El saldo insuficiente responde **422** con `detail: "Saldo no disponible"` y `code: SALDO_NO_DISPONIBLE`. Las excepciones de dominio son una jerarquía `sealed`, mapeada con un `switch` exhaustivo en un `@RestControllerAdvice`.

## Alternativas consideradas

400 (mezcla errores de formato con reglas de negocio). 409 (no es un conflicto de estado del recurso).

## Consecuencias

El cliente distingue "pedido mal formado" (400) de "pedido válido que el negocio rechaza" (422) y puede decidir por `code`, sin parsear textos.
