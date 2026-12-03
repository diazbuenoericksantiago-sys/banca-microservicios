# Calidad

## Política

- **Cobertura unitaria ≥ 80 %** de líneas **y** ramas, por módulo, medida solo con pruebas unitarias. Las pruebas
  de integración no inflan la cifra.
- **Cero hallazgos de severidad media o superior** en SonarQube (issues y security hotspots) y en Snyk
  (dependencias, contenedores, IaC).
- Ningún commit salta el gate (`--no-verify` no se usa). Una vulnerabilidad sin corrección disponible no se ignora
  en silencio: se documenta y se decide explícitamente. Las excepciones vigentes están en
  [seguridad](seguridad.md#excepciones-documentadas-del-código) (código) y en
  [despliegue en AWS](despliegue-aws.md#excepciones-documentadas) (IaC).

JaCoCo excluye solo lo que no tiene lógica: `*Application` (main), configuración de ensamblaje (`**/config/**`),
DTO y records de transporte, y entidades JPA. El dominio y la aplicación se miden completos.

## Gate local antes de cada commit

El hook versionado en `.githooks/pre-commit` ejecuta [`scripts/quality/quality-gate.sh`](../scripts/quality/quality-gate.sh)
y solo analiza lo que cambió en el commit:

| Si cambió… | Se ejecuta |
|---|---|
| `*.java`, `pom.xml`, recursos | Spotless (formato), pruebas unitarias, `jacoco:check` (≥ 80 %), análisis de **SonarQube** con el quality gate `Banca-Gate` y una consulta adicional que falla ante cualquier issue o hotspot MEDIUM, HIGH o BLOCKER |
| `pom.xml` | `snyk test` (dependencias de Maven) |
| `deploy/terraform/**`, `deploy/helm/**` | [`scripts/iac/validate.sh`](../scripts/iac/validate.sh) (`terraform validate`, tflint, `helm lint`, kubeconform y Trivy) + `snyk iac test` |
| `Dockerfile` | build de ambas imágenes + `snyk container test` |

El análisis estático del código Java (SAST) lo cubren SonarQube en local y CodeQL en CI.

### Preparación (una vez)

```powershell
scripts/quality/install-hooks.ps1                      # git config core.hooksPath .githooks
docker compose --profile quality up -d sonarqube       # SonarQube Community en http://localhost:9000
scripts/quality/sonar-setup.ps1                        # crea el proyecto, el gate "Banca-Gate" y un token
npx snyk auth                                          # inicia sesión en Snyk desde el navegador
```

`sonar-setup` guarda `SONAR_HOST_URL` y `SONAR_TOKEN` en `.quality.env`, que git ignora.

Si el puerto 9000 ya está ocupado (por ejemplo, por otro SonarQube), se publica en otro puerto y se indica la URL
al setup; desde ese momento el gate la toma de `.quality.env`:

```powershell
$env:SONAR_PORT = "9100"; docker compose --profile quality up -d --wait sonarqube
$env:SONAR_HOST_URL = "http://localhost:9100"; scripts/quality/sonar-setup.ps1
```

Quality gate **Banca-Gate** (SonarQube):

| Métrica | Condición |
|---|---|
| Security Rating | A o B |
| Reliability Rating | A o B |
| Maintainability Rating | A |
| Cobertura | ≥ 80 % |
| Líneas duplicadas | ≤ 3 % |

El gate de Sonar tolera rating B por sí solo. Lo que impone el cero real es `scripts/quality/sonar-check.mjs`, que
consulta la API y falla ante **cualquier** issue o security hotspot de severidad media o superior, aunque el rating
siga en B.

Ejecución manual de todo el gate, sin depender de lo que esté en stage:

```bash
sh scripts/quality/quality-gate.sh --full
```

## Componentes vulnerables corregidos

Los escaneos de las imágenes (Trivy y `snyk container test`) encontraron hallazgos de severidad media o superior que
venían de las versiones por defecto. Cada uno se corrigió en origen, sin ignorarlo:

| Componente | Origen | Corrección |
|---|---|---|
| `org.postgresql:postgresql` 42.7.14 (críticos y altos) | BOM de Spring Boot 4.2.0 | Propiedad `postgresql.version` = 42.7.15 en el POM raíz |
| `at.yawk.lz4:lz4-java` 1.11.2, `org.xerial.snappy:snappy-java` 1.1.10.7 | Transitivas de `kafka-clients` | Fijadas en `dependencyManagement` (1.11.4 y 1.1.10.12) |
| `com.linecorp.armeria:armeria` 1.33.4 (alto y medio; solo pruebas) | `karate-core` 1.5.2 | Propiedad `armeria.version` = 1.43.1 en `dependencyManagement` |
| `org.glassfish.jaxb:jaxb-core` 4.0.9: XXE sin versión corregida | `hibernate-core` → `jaxb-runtime` | Se excluye `jaxb-runtime` del starter de JPA y se desactiva `hibernate.xml_mapping_enabled`. Hibernate solo usa JAXB para mapeos XML (`orm.xml`, `hbm.xml`), y aquí todo se mapea con anotaciones. |
| Paquetes del SO de Ubuntu 26.04: 100 hallazgos, 83 sin parche | Imagen `eclipse-temurin:21-jre` | Runtime sobre `eclipse-temurin:21-jre-alpine` con `apk upgrade` al construir. La imagen base queda fijada por digest y Dependabot la actualiza. |

Cuando la BOM de Spring Boot incorpore versiones corregidas, se quitan los overrides: la actualización de Boot que
propone Dependabot es el momento de revisarlos.

## Integración continua

GitHub Actions replica el gate en cada PR y en cada push a `main`:

| Workflow | Contenido |
|---|---|
| `ci.yml` | `./mvnw verify`: unitarias, ArchUnit, integración con Testcontainers y Karate. Además JaCoCo ≥ 80 %, Spotless, Javadoc y `BaseDatos.sql` al día. En otro job: validación de la IaC y de los workflows (actionlint con shellcheck). |
| `security.yml` | CodeQL (SAST), Trivy (dependencias, imágenes e IaC), Gitleaks (secretos), Snyk |
| `e2e.yml` | `docker compose up --wait` + colección Postman con Newman |
| `deploy.yml` / `destroy.yml` | Manuales (`workflow_dispatch`): OIDC hacia AWS, build multi-arquitectura, push a ECR, `terraform apply` y `helm upgrade` / `terraform destroy` |

`dependabot.yml` propone actualizaciones semanales de Maven, Actions, Docker y Terraform.

## Estilo y documentación

- Formato con **Spotless** (Palantir Java Format) y `.editorconfig`.
- Javadoc en las APIs públicas del dominio, de la aplicación y del chassis.
- Conventional Commits, un commit por fase verificada.
- Decisiones de arquitectura registradas como ADR en [`docs/adr`](adr).
