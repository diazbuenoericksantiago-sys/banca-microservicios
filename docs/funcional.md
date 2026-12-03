# Documento funcional

## Actores y roles

| Rol | Quién | Puede |
|---|---|---|
| `ADMIN` | Operador del banco (usuario `admin`, creado al arrancar) | Todo: gestionar clientes y cuentas, registrar y revertir movimientos, ver cualquier reporte. |
| `CLIENTE` | Cliente del banco (inicia sesión con su identificación) | Ver y modificar sus datos de contacto, ver sus cuentas y movimientos, registrar movimientos en sus cuentas, pedir su estado de cuenta. |

Un cliente que pide un recurso ajeno recibe **404**, igual que si no existiera, para no revelar qué identificadores
son válidos (OWASP API1:2023, BOLA/IDOR).

## Entidades y reglas

### Persona y Cliente

`Cliente` hereda de `Persona` (JPA `JOINED`: tabla `persona` con PK propia y `cliente` con FK a ella).

| Campo | Regla |
|---|---|
| nombre | Obligatorio, hasta 120 caracteres: letras (con tildes), espacios, `.`, `'` y `-`. Se normalizan los espacios. |
| genero | `MASCULINO`, `FEMENINO` u `OTRO` |
| edad | 18 a 120 |
| identificacion | 10 dígitos (cédula) o 13 (RUC). **Única.** Se devuelve enmascarada (`******0001`). |
| direccion | 3 a 200 caracteres: letras, dígitos, espacios y `. , # ° / -` (lista blanca; sin saltos de línea ni `;`, `<`, `>`) |
| telefono | 7 a 15 dígitos, `+` opcional. Se devuelve enmascarado. |
| clienteId | UUID generado por el servidor; es el identificador público |
| contrasena | Mínimo configurable (4 por defecto, por los casos de uso) y máximo 72 bytes (límite de bcrypt). Se guarda con bcrypt y **nunca se devuelve**. |
| estado | `true` por defecto |

- **Alta:** emite `ClienteCreado`.
- **Modificación:** el ADMIN cambia cualquier dato. El propio cliente solo cambia dirección, teléfono y contraseña.
  Cada cambio emite `ClienteActualizado`. Con `If-Match` se aplica bloqueo optimista: un ETag viejo devuelve 412.
- **Eliminación:** es lógica (`eliminado_en`); el cliente deja de verse y de poder iniciar sesión. Emite
  `ClienteEliminado`, y cuenta-service inactiva todas sus cuentas. El historial se conserva por trazabilidad.
- **Inicio de sesión:** con 5 intentos fallidos seguidos la cuenta de acceso se bloquea 15 minutos. Un cliente
  inactivo no puede iniciar sesión.

### Cuenta

| Campo | Regla |
|---|---|
| numeroCuenta | 6 a 20 dígitos. **Único.** Es la clave natural en la API. |
| tipo | `Ahorros` o `Corriente`; no distingue mayúsculas |
| saldoInicial | ≥ 0, dos decimales. **Inmutable.** |
| saldoDisponible | Empieza igual al saldo inicial; cambia solo con movimientos |
| estado | `true` por defecto |
| clienteId | Debe existir y estar activo en la réplica local; si no, 422 `CLIENTE_NO_DISPONIBLE` |

- **Consistencia eventual:** justo después de crear un cliente, la apertura de su cuenta puede responder 422
  `CLIENTE_NO_DISPONIBLE` durante unos milisegundos, hasta que llega el evento. El cliente HTTP reintenta; la
  colección Postman y k6 lo hacen.
- Las cuentas **no se eliminan** (CRU). Se inactivan con `PATCH {"estado": false}` o por el borrado del cliente.

### Movimiento

| Campo | Regla |
|---|---|
| valor | Distinto de 0, dos decimales. **Positivo = depósito, negativo = retiro** (el tipo se deriva del signo). |
| fecha | La pone el servidor (`Clock` inyectado), guardada en UTC |
| saldo | Saldo de la cuenta **después** del movimiento (snapshot para auditoría y reporte) |
| descripcion | Opcional; por defecto `"Deposito de 600"` / `"Retiro de 575"` |
| movimientoId | UUID público |
| reversoDe | Si es un reverso, el movimiento que compensa |

Reglas, en este orden y dentro de una transacción con la fila de la cuenta bloqueada:

1. La cuenta existe y es del usuario, o el usuario es ADMIN. Si no, 404.
2. La cuenta está activa. Si no, 422 `CUENTA_INACTIVA`.
3. `saldoDisponible + valor ≥ 0`. Si no, **422 `SALDO_NO_DISPONIBLE` con el mensaje "Saldo no disponible"** (F3).
4. Se actualiza el saldo de la cuenta y se inserta el movimiento con el saldo resultante (F2).

Además:

- **Idempotencia:** `POST /movimientos` exige `Idempotency-Key` (UUID). La misma clave con el mismo cuerpo devuelve
  el resultado original con `Idempotent-Replayed: true`. Con otro cuerpo responde 422 `IDEMPOTENCY_KEY_REUSED`. Las
  claves son por usuario y se purgan a las 24 h.
- **Inmutabilidad contable:** PUT y PATCH de un movimiento solo cambian la descripción. Un error de monto se corrige
  con `POST /movimientos/{id}/reverso`, que crea el movimiento opuesto. Cada movimiento admite un único reverso
  (restricción `UNIQUE`); un segundo intento responde 409 `MOVIMIENTO_YA_REVERTIDO`. Un reverso que dejaría saldo
  negativo también responde 422, y un reverso no se puede revertir (400).

## Reporte "Estado de cuenta" (F4)

```
GET /api/reportes?fecha=2022-02-01,2022-02-10&cliente={clienteId}[&formato=anidado|plano]
GET /api/reportes?fechaInicio=2022-02-01&fechaFin=2022-02-10&cliente={clienteId}
```

- El rango es inclusive y se interpreta en la zona horaria del banco (`ZONA_BANCO`, por defecto `America/Guayaquil`).
  Un movimiento de las 23:30 del 10 de febrero en Ecuador pertenece al día 10, aunque en UTC sea el 11.
- Máximo 366 días. Si `fin < inicio`, se mezclan las dos formas o falta una fecha, responde 400.
- `cliente` es el `clienteId`. Un cliente solo puede pedir su propio reporte.
- Una sola consulta con JOIN y proyección a `record`, sin N+1. Usa el pool de **lectura** y está protegida por un
  bulkhead: si hay demasiados reportes simultáneos, responde 503 `CAPACIDAD_AGOTADA` con `Retry-After`, para no
  agotar las conexiones que necesitan los movimientos.

**`formato=anidado`** (por defecto): responde "cuentas asociadas con sus respectivos saldos + detalle de movimientos".

```json
{
  "clienteId": "22222222-2222-4222-8222-222222222222",
  "cliente": "Marianela Montalvo",
  "fechaInicio": "2022-02-01",
  "fechaFin": "2022-02-10",
  "cuentas": [
    {
      "numeroCuenta": "225487", "tipo": "Corriente", "saldoInicial": 100.00, "saldoDisponible": 700.00,
      "estado": true, "totalCreditos": 600.00, "totalDebitos": 0.00,
      "movimientos": [
        { "movimientoId": "aaaaaaaa-…-0002", "fecha": "2022-02-10T14:30:00Z", "tipo": "DEPOSITO",
          "valor": 600.00, "saldo": 700.00, "descripcion": "Deposito de 600" }
      ]
    }
  ]
}
```

Incluye todas las cuentas del cliente, incluso las que no tuvieron movimientos en el rango.

**`formato=plano`**: una fila por movimiento, con las columnas del ejemplo del enunciado (en camelCase) y ordenadas
por fecha descendente.

```json
[
  { "fecha": "2022-02-10", "cliente": "Marianela Montalvo", "numeroCuenta": "225487", "tipo": "Corriente",
    "saldoInicial": 100.00, "estado": true, "movimiento": 600.00, "saldoDisponible": 700.00 },
  { "fecha": "2022-02-08", "cliente": "Marianela Montalvo", "numeroCuenta": "496825", "tipo": "Ahorros",
    "saldoInicial": 540.00, "estado": true, "movimiento": -540.00, "saldoDisponible": 0.00 }
]
```

En la fila, `saldoDisponible` es el saldo **después de ese movimiento**, como en el ejemplo del enunciado. Este valor
coincide con el saldo actual de la cuenta solo si es su último movimiento.

## Listados

- Paginados: `page` (desde 0), `size` (máximo 100) y `sort`. La respuesta es
  `{contenido, pagina, tamano, totalElementos, totalPaginas}`.
- `sort` solo acepta propiedades de una **lista blanca**:
  - clientes: `nombre`, `creadoEn`;
  - cuentas: `numeroCuenta`, `creadoEn`;
  - movimientos: `fecha`, `valor`.

  Cualquier otra propiedad responde 400.
- `GET /movimientos` acepta filtrar por `numeroCuenta` y por `fechaInicio`/`fechaFin` (ISO, en la zona del banco).

## Errores

Todas las respuestas de error usan `application/problem+json` (RFC 9457) e incluyen:

- `code`: estable, pensado para que lo interprete un programa;
- `correlationId`: el mismo valor que el header `X-Correlation-Id`, para buscar la petición en los logs.

Los mensajes nunca reflejan la entrada del usuario ni trazas internas. El catálogo de códigos está en el
[README](../README.md#api).
