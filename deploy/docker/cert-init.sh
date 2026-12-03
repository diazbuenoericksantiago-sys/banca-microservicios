#!/bin/sh
# -----------------------------------------------------------------------------
# Genera, una sola vez, el material criptografico y las contrasenas del entorno local:
#   - CA propia y certificados TLS para el gateway (Nginx), PostgreSQL y Kafka.
#   - Par RSA para firmar JWT (cliente-service) y par RSA para JWE (cifrado opcional de cuerpos).
#   - Contrasenas aleatorias de PostgreSQL, de los usuarios por servicio y del operador administrador.
# Cada consumidor recibe solo su carpeta (montada con volume.subpath): principio de minimo privilegio.
# Nada de esto se versiona; borrar el volumen "secretos" regenera todo.
# -----------------------------------------------------------------------------
set -eu

RAIZ=/secretos
if [ -f "$RAIZ/.listo" ]; then
  echo "cert-init: los secretos ya existen, no se regeneran."
  exit 0
fi

apk add --no-cache openssl >/dev/null
umask 077
TMP=$(mktemp -d)
cd "$TMP"

# --- Autoridad certificadora local -------------------------------------------
openssl req -x509 -newkey rsa:3072 -nodes -days 825 -subj "/CN=Banca Dev CA" \
  -keyout ca.key -out ca.crt \
  -addext "basicConstraints=critical,CA:TRUE" -addext "keyUsage=critical,keyCertSign,cRLSign" 2>/dev/null

emitir() {
  nombre=$1
  sans=$2
  openssl req -newkey rsa:2048 -nodes -subj "/CN=$nombre" -keyout "$nombre.key" -out "$nombre.csr" 2>/dev/null
  printf 'subjectAltName=%s\nextendedKeyUsage=serverAuth\nkeyUsage=critical,digitalSignature,keyEncipherment\nbasicConstraints=critical,CA:FALSE\n' \
    "$sans" > "$nombre.ext"
  openssl x509 -req -in "$nombre.csr" -CA ca.crt -CAkey ca.key -CAcreateserial -days 397 \
    -out "$nombre.crt" -extfile "$nombre.ext" 2>/dev/null
}
emitir gateway "DNS:localhost,DNS:banca.local,IP:127.0.0.1"
emitir postgres "DNS:postgres"
emitir kafka "DNS:kafka"

# --- Llaves de aplicacion ------------------------------------------------------
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt-private.pem 2>/dev/null
openssl pkey -in jwt-private.pem -pubout -out jwt-public.pem
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwe-private.pem 2>/dev/null
openssl pkey -in jwe-private.pem -pubout -out jwe-public.pem

clave() { openssl rand -base64 32 | tr -d '/+=\n' | cut -c1-32; }

# --- Gateway (nginx-unprivileged, uid 101) --------------------------------------
mkdir -p "$RAIZ/gateway"
cat gateway.crt ca.crt > "$RAIZ/gateway/tls.crt"
cp gateway.key "$RAIZ/gateway/tls.key"
cp ca.crt "$RAIZ/gateway/ca.crt"
chown -R 101:101 "$RAIZ/gateway"

# --- PostgreSQL (uid 70 en la imagen alpine) ------------------------------------
mkdir -p "$RAIZ/postgres"
cp postgres.crt "$RAIZ/postgres/server.crt"
cp postgres.key "$RAIZ/postgres/server.key"
for nombre in postgres-password cliente-owner-password cliente-app-password cuenta-owner-password cuenta-app-password; do
  clave > "$RAIZ/postgres/$nombre"
done
chown -R 70:70 "$RAIZ/postgres"

# --- Kafka (uid 1000 en apache/kafka) -------------------------------------------
mkdir -p "$RAIZ/kafka"
cat kafka.key kafka.crt > "$RAIZ/kafka/keystore.pem"
cp ca.crt "$RAIZ/kafka/ca.crt"
printf 'security.protocol=SSL\nssl.truststore.type=PEM\nssl.truststore.location=/etc/kafka/secrets/ca.crt\n' \
  > "$RAIZ/kafka/cliente-ssl.properties"
chown -R 1000:1000 "$RAIZ/kafka"

# --- Microservicios (uid 10001) --------------------------------------------------
# Los archivos de app/ se leen con spring.config.import=configtree: el nombre del archivo es la propiedad.
for servicio in cliente cuenta; do
  mkdir -p "$RAIZ/$servicio/app"
  cp ca.crt jwt-public.pem jwe-private.pem jwe-public.pem "$RAIZ/$servicio/"
  cp "$RAIZ/postgres/$servicio-app-password" "$RAIZ/$servicio/app/spring.datasource.password"
  cp "$RAIZ/postgres/$servicio-owner-password" "$RAIZ/$servicio/app/spring.flyway.password"
done
cp jwt-private.pem "$RAIZ/cliente/"
clave > "$RAIZ/cliente/app/banca.cliente.admin.contrasena"
chown -R 10001:10001 "$RAIZ/cliente" "$RAIZ/cuenta"

chmod -R go-rwx "$RAIZ"
touch "$RAIZ/.listo"
rm -rf "$TMP"
echo "cert-init: CA, certificados, llaves y contrasenas generados."
