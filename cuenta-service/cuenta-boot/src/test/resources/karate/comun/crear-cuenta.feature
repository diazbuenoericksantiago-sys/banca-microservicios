@ignore
Feature: Crea una cuenta como administrador (reutilizable)

  Scenario:
    Given url baseUrl
    And path 'api', 'cuentas'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request { numeroCuenta: '#(numero)', tipo: '#(tipo)', saldoInicial: '#(saldoInicial)', clienteId: '#(clienteId)' }
    When method post
    Then status 201
    * def cuenta = response
