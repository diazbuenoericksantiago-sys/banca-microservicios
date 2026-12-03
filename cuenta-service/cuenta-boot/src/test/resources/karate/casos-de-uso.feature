Feature: Casos de uso del enunciado (seccion 8): cuentas, movimientos y estado de cuenta

  Background:
    * url baseUrl
    * def crear = function(numero, tipo, saldo, cliente) { return karate.call('classpath:karate/comun/crear-cuenta.feature', { numero: numero, tipo: tipo, saldoInicial: saldo, clienteId: cliente }).cuenta }
    * def mover = function(token, numero, valor) { return karate.call('classpath:karate/comun/movimiento.feature', { token: token, numero: numero, valor: valor }) }

  Scenario: Casos 2 a 5 - cuentas, movimientos y reporte de Marianela Montalvo
    # Caso 2: creacion de cuentas
    * def c1 = crear('478758', 'Ahorros', 2000, joseLema)
    * match c1 == { numeroCuenta: '478758', tipo: 'Ahorros', saldoInicial: 2000.00, saldoDisponible: 2000.00, estado: true, clienteId: '#(joseLema)' }
    * def c2 = crear('225487', 'Corriente', 100, marianelaMontalvo)
    * def c3 = crear('495878', 'Ahorros', 0, juanOsorio)
    * def c4 = crear('496825', 'Ahorros', 540, marianelaMontalvo)
    # Caso 4: nueva cuenta corriente para Jose Lema
    * def c5 = crear('585545', 'Corriente', 1000, joseLema)
    * match c5.tipo == 'Corriente'

    # Caso 3: movimientos (cada cliente opera su propia cuenta)
    * def m1 = mover(tokenCliente(joseLema), '478758', -575)
    * match m1.estado == 201
    * match m1.movimiento contains { tipo: 'RETIRO', valor: -575.00, saldo: 1425.00, descripcion: 'Retiro de 575' }
    * def m2 = mover(tokenCliente(marianelaMontalvo), '225487', 600)
    * match m2.movimiento contains { tipo: 'DEPOSITO', valor: 600.00, saldo: 700.00, descripcion: 'Deposito de 600' }
    * def m3 = mover(tokenCliente(juanOsorio), '495878', 150)
    * match m3.movimiento.saldo == 150.00
    * def m4 = mover(tokenCliente(marianelaMontalvo), '496825', -540)
    * match m4.movimiento.saldo == 0.00

    # Caso 5: estado de cuenta de Marianela Montalvo (fechas en la zona horaria del banco)
    * def hoy = java.time.LocalDate.now(java.time.ZoneId.of('America/Guayaquil')) + ''
    Given path 'api', 'reportes'
    And header Authorization = 'Bearer ' + tokenCliente(marianelaMontalvo)
    And param fecha = hoy + ',' + hoy
    And param cliente = marianelaMontalvo
    And param formato = 'plano'
    When method get
    Then status 200
    And match response == '#[2]'
    And match each response contains { fecha: '#(hoy)', cliente: 'Marianela Montalvo', estado: true }
    And match response contains { fecha: '#string', cliente: 'Marianela Montalvo', numeroCuenta: '225487', tipo: 'Corriente', saldoInicial: 100.00, estado: true, movimiento: 600.00, saldoDisponible: 700.00 }
    And match response contains { fecha: '#string', cliente: 'Marianela Montalvo', numeroCuenta: '496825', tipo: 'Ahorros', saldoInicial: 540.00, estado: true, movimiento: -540.00, saldoDisponible: 0.00 }

    Given path 'api', 'reportes'
    And header Authorization = 'Bearer ' + tokenAdmin
    And param fechaInicio = hoy
    And param fechaFin = hoy
    And param cliente = marianelaMontalvo
    When method get
    Then status 200
    And match response.cuentas == '#[2]'
    And match response.cuentas[*].numeroCuenta contains only ['225487', '496825']

  Scenario: F3 - un retiro mayor al saldo se rechaza con "Saldo no disponible"
    * def numero = numeroNuevo()
    * def cuenta = crear(numero, 'Ahorros', 100, juanOsorio)
    * def retiro = mover(tokenAdmin, numero, -100.01)
    * match retiro.estado == 422
    * match retiro.movimiento contains { code: 'SALDO_NO_DISPONIBLE', detail: 'Saldo no disponible', status: 422 }

    Given path 'api', 'cuentas', numero
    And header Authorization = 'Bearer ' + tokenAdmin
    When method get
    Then status 200
    And match response.saldoDisponible == 100.00

  Scenario: Idempotencia - el mismo Idempotency-Key no duplica el movimiento
    * def numero = numeroNuevo()
    * def cuenta = crear(numero, 'Corriente', 0, joseLema)
    * def clave = uuid()
    * def primero = karate.call('classpath:karate/comun/movimiento.feature', { token: tokenAdmin, numero: numero, valor: 50, clave: clave })
    * def reintento = karate.call('classpath:karate/comun/movimiento.feature', { token: tokenAdmin, numero: numero, valor: 50, clave: clave })
    * match reintento.estado == 201
    * match reintento.movimiento.movimientoId == primero.movimiento.movimientoId
    * match reintento.movimiento.saldo == 50.00

  Scenario: IDOR - un cliente no puede consultar ni mover la cuenta de otro
    * def numero = numeroNuevo()
    * def cuenta = crear(numero, 'Ahorros', 300, joseLema)

    Given path 'api', 'cuentas', numero
    And header Authorization = 'Bearer ' + tokenCliente(juanOsorio)
    When method get
    Then status 404

    * def ajeno = mover(tokenCliente(juanOsorio), numero, -300)
    * match ajeno.estado == 404

  Scenario: Reverso - corrige un movimiento con su compensacion
    * def numero = numeroNuevo()
    * def cuenta = crear(numero, 'Ahorros', 1000, joseLema)
    * def retiro = mover(tokenAdmin, numero, -200)

    Given path 'api', 'movimientos', retiro.movimiento.movimientoId, 'reverso'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method post
    Then status 201
    And match response contains { tipo: 'DEPOSITO', valor: 200.00, saldo: 1000.00, reversoDe: '#(retiro.movimiento.movimientoId)' }

  Scenario Outline: Validaciones - <caso> responde 400
    Given path 'api', 'cuentas'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request <cuerpo>
    When method post
    Then status 400
    And match response.code == '<codigo>'

    Examples:
      | caso              | codigo             | cuerpo                                                                                                           |
      | numero con SQL    | VALIDACION         | { numeroCuenta: "1' OR '1'='1", tipo: 'Ahorros', saldoInicial: 1, clienteId: '#(joseLema)' }                     |
      | tipo inexistente  | VALIDACION         | { numeroCuenta: '7777777', tipo: 'Plazo fijo', saldoInicial: 1, clienteId: '#(joseLema)' }                       |
      | saldo negativo    | VALIDACION         | { numeroCuenta: '7777777', tipo: 'Ahorros', saldoInicial: -1, clienteId: '#(joseLema)' }                         |
      | asignacion masiva | SOLICITUD_INVALIDA | { numeroCuenta: '7777777', tipo: 'Ahorros', saldoInicial: 1, clienteId: '#(joseLema)', saldoDisponible: 99999 }  |

  Scenario: Sin token se responde 401
    Given path 'api', 'cuentas'
    When method get
    Then status 401
