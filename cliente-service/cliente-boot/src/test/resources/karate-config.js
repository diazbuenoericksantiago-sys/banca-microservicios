function fn() {
  var config = {
    baseUrl: karate.properties['baseUrl'] || 'http://localhost:8081',
    adminUsuario: karate.properties['adminUsuario'],
    adminClave: karate.properties['adminClave']
  };
  config.identificacionNueva = function () {
    return '' + (1000000000 + Math.floor(Math.random() * 8999999999));
  };
  karate.configure('connectTimeout', 5000);
  karate.configure('readTimeout', 10000);
  return config;
}
