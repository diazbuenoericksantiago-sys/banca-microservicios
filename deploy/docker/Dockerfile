# syntax=docker/dockerfile:1.7
# -----------------------------------------------------------------------------
# Imagen de un microservicio (cliente o cuenta) a partir del monorepo.
#   docker build -f deploy/docker/Dockerfile --build-arg SERVICIO=cuenta -t banca/cuenta-service .
#
# Etapas:
#   build    compila solo el servicio pedido y sus modulos (cache de ~/.m2 entre builds).
#   capas    separa el jar en capas (dependencias cambian poco; la aplicacion, en cada commit).
#   runtime  JRE 21 sobre Alpine (superficie minima), parches del SO al construir, usuario sin privilegios
#            y archivo CDS para arrancar mas rapido al escalar.
#
# Las imagenes base van fijadas por digest (indice multi-arquitectura amd64/arm64); Dependabot las actualiza.
# -----------------------------------------------------------------------------
FROM eclipse-temurin:21-jdk@sha256:c861c938f5ca89b5f2c22ac53d1dc270a1b029bace4fbccb6aa7966d569656d0 AS build
ARG SERVICIO
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY platform/ platform/
COPY cliente-service/ cliente-service/
COPY cuenta-service/ cuenta-service/
# La descarga de Maven que hace el wrapper no tiene reintentos propios: un rechazo puntual de Maven Central
# (visto en CI) tumbaria el build, asi que se reintenta antes de compilar. Las dependencias ya se reintentan solas.
RUN --mount=type=cache,target=/root/.m2 \
    test -n "${SERVICIO}" && chmod +x mvnw && \
    for intento in 1 2 3; do \
      ./mvnw -q -v > /dev/null && break; \
      if [ "$intento" -eq 3 ]; then exit 1; fi; \
      sleep $((intento * 10)); \
    done && \
    ./mvnw -B -ntp -pl "${SERVICIO}-service/${SERVICIO}-boot" -am package \
      -DskipTests -Djacoco.skip=true -Dspotless.check.skip=true -Dmaven.javadoc.skip=true

FROM eclipse-temurin:21-jdk@sha256:c861c938f5ca89b5f2c22ac53d1dc270a1b029bace4fbccb6aa7966d569656d0 AS capas
ARG SERVICIO
WORKDIR /capas
COPY --from=build /src/${SERVICIO}-service/${SERVICIO}-boot/target/${SERVICIO}-service.jar app.jar
COPY deploy/docker/GenerarLlavesCds.java /tmp/
RUN java -Djarmode=tools -jar app.jar extract --layers --destination extraido && \
    java /tmp/GenerarLlavesCds.java /capas/llaves-cds

FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70 AS runtime
ARG SERVICIO
LABEL org.opencontainers.image.title="${SERVICIO}-service" \
      org.opencontainers.image.source="https://github.com/diazbuenoericksantiago-sys/banca-microservicios" \
      org.opencontainers.image.licenses="MIT"
# apk upgrade aplica los parches publicados despues de la imagen base (el escaneo exige cero CVE medios o superiores)
RUN apk upgrade --no-cache && \
    addgroup -S -g 10001 banca && \
    adduser -S -D -H -u 10001 -G banca -s /sbin/nologin banca
WORKDIR /app
COPY --from=capas /capas/extraido/dependencies/ ./
COPY --from=capas /capas/extraido/spring-boot-loader/ ./
COPY --from=capas /capas/extraido/snapshot-dependencies/ ./
COPY --from=capas /capas/extraido/application/ ./

# Entrenamiento CDS: arranca el contexto sin conectarse a la base ni a Kafka y guarda las clases cargadas.
RUN --mount=type=bind,from=capas,source=/capas/llaves-cds,target=/llaves \
    java -XX:ArchiveClassesAtExit=app.jsa -Xlog:cds=error -Xlog:cds+dynamic=error \
      -Dspring.context.exit=onRefresh -jar app.jar \
      --spring.main.banner-mode=off \
      --logging.level.root=WARN \
      --spring.flyway.enabled=false \
      --spring.jpa.hibernate.ddl-auto=none \
      --spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
      --spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      --spring.kafka.admin.auto-create=false \
      --banca.chassis.security.jwt-public-key=file:/llaves/publica.pem \
      --banca.cliente.jwt.private-key=file:/llaves/privada.pem && \
    chown -R banca:banca /app

USER 10001:10001
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -XX:SharedArchiveFile=/app/app.jsa -Xshare:auto -Djava.io.tmpdir=/tmp"
EXPOSE 8081 8082
# wget de BusyBox ya viene en la imagen (sin instalar curl) y sale con error ante cualquier respuesta 4xx/5xx
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD ["/bin/sh", "-c", "wget -q -O /dev/null http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health/readiness"]
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
