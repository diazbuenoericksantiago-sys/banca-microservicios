@ignore
Feature: Obtiene un token JWT (reutilizable)

  Scenario:
    Given url baseUrl
    And path 'api', 'auth', 'token'
    And request { usuario: '#(usuario)', contrasena: '#(contrasena)' }
    When method post
    Then status 200
    And match response == { accessToken: '#string', tokenType: 'Bearer', expiresIn: '#number', rol: '#string' }
    * def token = response.accessToken
