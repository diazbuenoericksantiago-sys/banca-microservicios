# 0014. Mapeo con MapStruct solo donde es 1:1

Estado: aceptada

## Contexto

Hexagonal implica mapear entre DTO, modelo de dominio y entidades JPA.

## Decisión

cliente-service usa MapStruct, porque sus mapeos son 1:1 y el código generado se verifica en compilación. cuenta-service usa mappers escritos a mano, porque sus mapeos tienen lógica: zona horaria del banco para las fechas del reporte, agrupación cuentas → movimientos, y normalización del número de cuenta en la ruta. Esa lógica queda explícita y probada al 100 %.

## Alternativas consideradas

MapStruct en todo (la lógica terminaría en `@AfterMapping` y expresiones en texto, difíciles de probar). Mapeo manual en todo (código repetitivo sin valor).

## Consecuencias

Dos estilos en el repositorio, cada uno donde aporta. El criterio está escrito aquí.
