#!/usr/bin/env node
// Demostracion de cifrado de peticiones y respuestas con JWE (RSA-OAEP-256 + A256GCM), sin dependencias.
//
// Requiere el stack levantado con JWE_ENABLED=true. Ejemplo (bash):
//   JWE_ENABLED=true docker compose up -d --wait
//   docker compose exec -T gateway cat /etc/nginx/tls/ca.crt > target/ca.crt
//   NODE_EXTRA_CA_CERTS=target/ca.crt ADMIN_CONTRASENA="$(scripts/dev/admin-password.sh)" node scripts/dev/jwe-demo.mjs
//
// Flujo:
//   1. Toma la llave publica de cifrado del servicio en GET /api/seguridad/jwks (use=enc).
//   2. Cifra el alta de un cliente y la envia con Content-Type: application/jose.
//   3. Pide la respuesta cifrada (Accept: application/jose) enviando su propia llave publica en X-Client-Jwk.
//   4. Descifra la respuesta con su llave privada.
import { constants, createCipheriv, createDecipheriv, createPublicKey, generateKeyPairSync, privateDecrypt, publicEncrypt, randomBytes } from 'node:crypto';

const BASE = process.env.BASE_URL ?? 'https://localhost:8443/api';
const contrasena = process.env.ADMIN_CONTRASENA;
if (!contrasena) {
  console.error('Define ADMIN_CONTRASENA (scripts/dev/admin-password.sh)');
  process.exit(2);
}

const b64u = (buf) => Buffer.from(buf).toString('base64url');
const OAEP = { padding: constants.RSA_PKCS1_OAEP_PADDING, oaepHash: 'sha256' };

/** JWE compacto: header.llaveCifrada.iv.textoCifrado.tag */
function cifrar(texto, jwkDestino) {
  const header = b64u(JSON.stringify({ alg: 'RSA-OAEP-256', enc: 'A256GCM', kid: jwkDestino.kid, cty: 'application/json' }));
  const cek = randomBytes(32);
  const iv = randomBytes(12);
  const llave = publicEncrypt({ key: createPublicKey({ key: jwkDestino, format: 'jwk' }), ...OAEP }, cek);
  const cipher = createCipheriv('aes-256-gcm', cek, iv).setAAD(Buffer.from(header, 'ascii'));
  const cifrado = Buffer.concat([cipher.update(texto, 'utf8'), cipher.final()]);
  return [header, b64u(llave), b64u(iv), b64u(cifrado), b64u(cipher.getAuthTag())].join('.');
}

function descifrar(compacto, llavePrivada) {
  const [header, llave, iv, cifrado, tag] = compacto.split('.');
  const cek = privateDecrypt({ key: llavePrivada, ...OAEP }, Buffer.from(llave, 'base64url'));
  const decipher = createDecipheriv('aes-256-gcm', cek, Buffer.from(iv, 'base64url'))
    .setAAD(Buffer.from(header, 'ascii'))
    .setAuthTag(Buffer.from(tag, 'base64url'));
  return Buffer.concat([decipher.update(Buffer.from(cifrado, 'base64url')), decipher.final()]).toString('utf8');
}

const jwks = await (await fetch(`${BASE}/seguridad/jwks`)).json();
const llaveServicio = jwks.keys.find((k) => k.use === 'enc');
if (!llaveServicio) {
  console.error('El servicio no publica llave de cifrado: levanta el stack con JWE_ENABLED=true');
  process.exit(1);
}

const login = await fetch(`${BASE}/auth/token`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ usuario: process.env.ADMIN_USUARIO ?? 'admin', contrasena }),
});
const { accessToken } = await login.json();

// Llave efimera del cliente: el servicio cifra la respuesta con su parte publica
const { publicKey, privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
const jwkCliente = publicKey.export({ format: 'jwk' });

const alta = {
  nombre: 'Cliente Cifrado',
  genero: 'OTRO',
  edad: 30,
  identificacion: '19' + String(Date.now()).slice(-8),
  direccion: 'Quito centro',
  telefono: '0991112233',
  contrasena: 'clave-segura',
};
const peticion = cifrar(JSON.stringify(alta), llaveServicio);
console.log(`Peticion cifrada (${peticion.length} bytes): ${peticion.slice(0, 80)}...`);

const respuesta = await fetch(`${BASE}/clientes`, {
  method: 'POST',
  headers: {
    Authorization: `Bearer ${accessToken}`,
    'Content-Type': 'application/jose',
    Accept: 'application/jose',
    'X-Client-Jwk': JSON.stringify(jwkCliente),
  },
  body: peticion,
});
const cuerpo = await respuesta.text();
console.log(`HTTP ${respuesta.status} ${respuesta.headers.get('content-type')}`);
console.log(`Respuesta cifrada: ${cuerpo.slice(0, 80)}...`);
console.log('Respuesta descifrada:', JSON.parse(descifrar(cuerpo, privateKey)));
process.exit(respuesta.status === 201 ? 0 : 1);
