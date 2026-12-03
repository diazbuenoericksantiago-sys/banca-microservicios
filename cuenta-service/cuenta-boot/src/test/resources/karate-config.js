function fn() {
  var Tokens = Java.type('com.banca.cuenta.it.Tokens');
  var config = {
    baseUrl: karate.properties['baseUrl'] || 'http://localhost:8082',
    joseLema: karate.properties['joseLema'],
    marianelaMontalvo: karate.properties['marianelaMontalvo'],
    juanOsorio: karate.properties['juanOsorio'],
    tokenAdmin: Tokens.admin()
  };
  config.tokenCliente = function (clienteId) {
    return Tokens.cliente(clienteId);
  };
  config.numeroNuevo = function () {
    return '' + (1000000000 + Math.floor(Math.random() * 8999999999));
  };
  config.uuid = function () {
    return java.util.UUID.randomUUID() + '';
  };
  karate.configure('connectTimeout', 5000);
  karate.configure('readTimeout', 10000);
  return config;
}
