// Prueba de carga de POST /api/movimientos (el endpoint mas exigido: bloqueo pesimista + idempotencia + saldo).
//
//   scripts/perf/k6.sh                      contra el stack local (docker compose), 40 movimientos/s
//   RPS=150 DURACION=5m scripts/perf/k6.sh  contra EKS, para ver al HPA agregar replicas
//
// Variables: BASE_URL, ADMIN_USUARIO, ADMIN_CONTRASENA, RPS (objetivo), DURACION (meseta), CUENTAS (cuentas en juego).
//
// Al terminar, teardown verifica la integridad: en cada cuenta, saldo disponible = saldo inicial + suma de sus
// movimientos. Con concurrencia alta sobre pocas cuentas esto demuestra que el bloqueo pesimista no pierde
// actualizaciones.
//
// En local el gateway limita a 50 peticiones/s por IP (rate limit del borde): por eso el objetivo por defecto es 40.
import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'https://banca.local:8443/api';
const RPS = Number(__ENV.RPS || 40);
const DURACION = __ENV.DURACION || '1m';
const CUENTAS = Number(__ENV.CUENTAS || 20);
const SALDO_INICIAL = 500;

export const options = {
  scenarios: {
    movimientos: {
      executor: 'ramping-arrival-rate',
      startRate: Math.max(1, Math.floor(RPS / 10)),
      timeUnit: '1s',
      preAllocatedVUs: 20,
      maxVUs: 200,
      stages: [
        { target: RPS, duration: '20s' },
        { target: RPS, duration: DURACION },
        { target: 0, duration: '10s' },
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{operacion:movimiento}': ['p(95)<300', 'p(99)<1000'],
    checks: ['rate>0.99'],
    'checks{verificacion:integridad}': ['rate==1'],
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

// 201 = aplicado; 422 = "Saldo no disponible" (regla de negocio esperada, no es un error del sistema)
http.setResponseCallback(http.expectedStatuses(200, 201, 422));

const json = (token) => ({
  headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
});

export function setup() {
  const login = http.post(
    `${BASE}/auth/token`,
    JSON.stringify({ usuario: __ENV.ADMIN_USUARIO || 'admin', contrasena: __ENV.ADMIN_CONTRASENA }),
    json(),
  );
  if (login.status !== 200) fail(`login admin: HTTP ${login.status}`);
  const token = login.json('accessToken');

  const cliente = http.post(
    `${BASE}/clientes`,
    JSON.stringify({
      nombre: 'Cliente Carga',
      genero: 'OTRO',
      edad: 30,
      identificacion: '18' + String(Date.now()).slice(-8),
      direccion: 'Quito centro',
      telefono: '0990000000',
      contrasena: 'carga-k6',
    }),
    json(token),
  );
  if (cliente.status !== 201) fail(`alta de cliente: HTTP ${cliente.status}`);
  const clienteId = cliente.json('clienteId');

  const prefijo = String(Date.now()).slice(-8);
  const cuentas = [];
  for (let i = 0; i < CUENTAS; i++) {
    const numero = `${prefijo}${String(i).padStart(3, '0')}`;
    const cuerpo = JSON.stringify({ numeroCuenta: numero, tipo: 'Ahorros', saldoInicial: SALDO_INICIAL, clienteId });
    // El cliente llega a cuenta-service por evento (consistencia eventual): se reintenta mientras tanto
    for (let intento = 0; intento < 60; intento++) {
      const r = http.post(`${BASE}/cuentas`, cuerpo, json(token));
      if (r.status === 201) {
        cuentas.push(numero);
        break;
      }
      if (r.status !== 422) fail(`alta de cuenta: HTTP ${r.status}`);
      sleep(0.25);
    }
  }
  if (cuentas.length !== CUENTAS) fail('el cliente no llego a cuenta-service');
  return { token, cuentas };
}

export default function (datos) {
  const numero = datos.cuentas[Math.floor(Math.random() * datos.cuentas.length)];
  // 60 % depositos y 40 % retiros: algunos retiros encuentran la cuenta sin saldo (422)
  const valor = Math.random() < 0.6 ? 1 + Math.floor(Math.random() * 50) : -(1 + Math.floor(Math.random() * 80));
  const params = json(datos.token);
  params.headers['Idempotency-Key'] = crypto.randomUUID();
  params.tags = { operacion: 'movimiento' };

  const r = http.post(`${BASE}/movimientos`, JSON.stringify({ numeroCuenta: numero, valor }), params);
  check(r, {
    'movimiento aplicado o saldo no disponible': (x) => x.status === 201 || x.status === 422,
    'el saldo nunca queda negativo': (x) => x.status !== 201 || x.json('saldo') >= 0,
    '422 solo por saldo': (x) => x.status !== 422 || x.json('code') === 'SALDO_NO_DISPONIBLE',
  });
}

export function teardown(datos) {
  for (const numero of datos.cuentas) {
    const cuenta = http.get(`${BASE}/cuentas/${numero}`, json(datos.token)).json();
    let suma = 0;
    let pagina = 0;
    let totalPaginas = 1;
    while (pagina < totalPaginas) {
      const r = http.get(`${BASE}/movimientos?numeroCuenta=${numero}&size=100&page=${pagina}`, json(datos.token));
      r.json('contenido').forEach((m) => (suma += Math.round(m.valor * 100)));
      totalPaginas = r.json('totalPaginas');
      pagina++;
    }
    const esperado = Math.round(cuenta.saldoInicial * 100) + suma;
    check(
      cuenta,
      { 'saldo = saldo inicial + suma de movimientos': (c) => Math.round(c.saldoDisponible * 100) === esperado },
      { verificacion: 'integridad' },
    );
  }
}
