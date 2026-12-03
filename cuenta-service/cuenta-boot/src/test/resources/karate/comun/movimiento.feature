@ignore
Feature: Registra un movimiento con una clave de idempotencia (reutilizable)

  Scenario:
    * def clave = karate.get('clave', uuid())
    Given url baseUrl
    And path 'api', 'movimientos'
    And header Authorization = 'Bearer ' + token
    And header Idempotency-Key = clave
    And request { numeroCuenta: '#(numero)', valor: '#(valor)' }
    When method post
    * def estado = responseStatus
    * def movimiento = response
