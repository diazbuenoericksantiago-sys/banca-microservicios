Feature: F1 - Gestion de clientes (/api/clientes)

  Background:
    * url baseUrl
    * def login = call read('classpath:karate/comun/login.feature') { usuario: '#(adminUsuario)', contrasena: '#(adminClave)' }
    * def tokenAdmin = login.token
    * def identificacion = identificacionNueva()
    * def joseLema =
      """
      {
        nombre: 'Jose Lema', genero: 'MASCULINO', edad: 35, identificacion: '#(identificacion)',
        direccion: 'Otavalo sn y principal', telefono: '098254785', contrasena: '1234'
      }
      """

  Scenario: Crear, consultar, modificar y eliminar un cliente
    Given path 'api', 'clientes'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request joseLema
    When method post
    Then status 201
    And match responseHeaders['ETag'][0] == '"0"'
    And match response ==
      """
      {
        clienteId: '#uuid', nombre: 'Jose Lema', genero: 'MASCULINO', edad: 35,
        identificacion: '#regex [*]+[0-9]{4}', direccion: 'Otavalo sn y principal',
        telefono: '#regex [*]+[0-9]{3}', estado: true
      }
      """
    * def clienteId = response.clienteId

    Given path 'api', 'clientes', clienteId
    And header Authorization = 'Bearer ' + tokenAdmin
    When method get
    Then status 200
    And match response.nombre == 'Jose Lema'

    Given path 'api', 'clientes', clienteId
    And header Authorization = 'Bearer ' + tokenAdmin
    And header If-Match = '"0"'
    And request { telefono: '0987654321' }
    When method patch
    Then status 200
    And match response.telefono == '#regex [*]+321'

    Given path 'api', 'clientes', clienteId
    And header Authorization = 'Bearer ' + tokenAdmin
    When method delete
    Then status 204

    Given path 'api', 'clientes', clienteId
    And header Authorization = 'Bearer ' + tokenAdmin
    When method get
    Then status 404

  Scenario: El cliente inicia sesion y consulta su perfil
    Given path 'api', 'clientes'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request joseLema
    When method post
    Then status 201

    * def sesion = call read('classpath:karate/comun/login.feature') { usuario: '#(identificacion)', contrasena: '1234' }
    Given path 'api', 'clientes', 'me'
    And header Authorization = 'Bearer ' + sesion.token
    When method get
    Then status 200
    And match response.nombre == 'Jose Lema'
    And match response !contains { contrasena: '#notnull' }

  Scenario Outline: Datos invalidos devuelven 400 (<caso>)
    * set joseLema.<campo> = <valor>
    Given path 'api', 'clientes'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request joseLema
    When method post
    Then status 400
    And match response.code == '#string'
    And match header Content-Type contains 'application/problem+json'

    Examples:
      | caso                 | campo          | valor                            |
      | menor de edad        | edad           | 17                               |
      | identificacion corta | identificacion | '123'                            |
      | inyeccion SQL        | nombre         | "Robert'); DROP TABLE persona;--" |
      | telefono con letras  | telefono       | '09ABC'                          |

  Scenario: Sin token responde 401
    Given path 'api', 'clientes'
    When method get
    Then status 401
    And match response.status == 401
