# printscript-service

Servicio de lenguaje de **PrintScript** para Snippet Searcher. Recibe código PrintScript y lo valida,
analiza (lint), formatea, ejecuta y testea usando las librerías de
[printscript](https://github.com/ing-sis-grupo10/printscript). No guarda estado: cada pedido trae todo
lo que necesita.

Implementa el contrato de los servicios de lenguaje (`snippet-searcher-infra/docs/contracts.md`) con la
librería [language-core](https://github.com/ing-sis-grupo10/language-core): los endpoints, la validación
de los pedidos y los errores los pone language-core, y este servicio solo tiene lo propio de PrintScript.

| Clase | Qué hace |
|---|---|
| `PrintScriptEngine` | Implementa `LanguageEngine`: llama al lexer, parser, analyzer, formatter e intérprete de printscript |
| `RulesMapper` | El catálogo de reglas de cada versión de PrintScript y su traducción a las reglas de la librería |
| `PrintscriptServiceApplication` | Declara el engine como bean; con eso language-core registra los endpoints |

## Requisitos

- Java 21
- Credenciales para leer GitHub Packages (las librerías de printscript y de language-core se descargan
  de ahí). En `~/.gradle/gradle.properties`:

  ```properties
  gpr.user=<usuario de GitHub>
  gpr.key=<token con permiso read:packages>
  ```

  Si no están, se usan las variables de entorno `GITHUB_ACTOR` / `GITHUB_TOKEN` (así corre en GitHub Actions).

## Uso

```sh
./gradlew bootRun   # levanta el servicio en http://localhost:8080
./gradlew build     # compila, corre los chequeos e instala el hook de pre-commit
./gradlew check     # tests + Spotless + Checkstyle + SpotBugs + cobertura (mínimo 80%)
```

## Trabajos por cola

Además de responder por HTTP, el servicio procesa pedidos de lint, formato y tests de Redis Streams
(`lint-requests.printscript`, `format-requests.printscript` y `test-requests.printscript`). Los workers los
trae language-core: acá solo se agrega la dependencia de Redis. Su README explica los reintentos y qué pasa si
un worker se cae.

| Variable de entorno | Para qué | Por defecto |
|---|---|---|
| `SPRING_DATA_REDIS_HOST` | Host de Redis | `localhost` |
| `SPRING_DATA_REDIS_PORT` | Puerto de Redis | `6379` |

Sin Redis el servicio arranca y responde por HTTP igual; los workers reintentan la conexión.

## Tests

| Test | Qué prueba |
|---|---|
| `PrintScriptContractTest` | El kit de tests de contrato (TCK) de language-core: que el servicio se comporta igual que cualquier otro lenguaje |
| `PrintScriptEngineCasesTest` | Que PrintScript valida, lintea, formatea y ejecuta bien. Un caso por carpeta en `src/test/resources/cases/<operación>/<versión>/<caso>/`, con `input.ps`, `rules.json` o `inputs.json` opcionales y `expected.json` (o `expected.ps`) |
| `PrintScriptWorkerTest` | Que cada operación funciona por la cola, contra un Redis real. Un caso por carpeta en `src/test/resources/cases/worker/<caso>/`. Necesita Docker andando; sin Docker se saltea |
| `RulesMapperTest` | Que sin reglas el servicio se comporta igual que PrintScript sin configuración |

## Docker

La imagen se construye en dos etapas. Las credenciales entran como secretos de BuildKit, así no quedan
en ninguna capa de la imagen:

```sh
docker build \
  --secret id=github_actor,env=GITHUB_ACTOR \
  --secret id=github_token,env=GITHUB_TOKEN \
  -t printscript-service .
docker run -p 8080:8080 printscript-service
```

## Calidad

| Herramienta | Qué hace |
|---|---|
| Spotless | Formato (Google Java Format, estilo AOSP) |
| Checkstyle | Convenciones de nombres, imports y estilo |
| SpotBugs | Bugs comunes por análisis estático |
| JaCoCo | Cobertura mínima del 80% |
| Hook de pre-commit | Antes de cada commit corre `spotlessCheck`, Checkstyle y los tests. Se instala con `./gradlew build` |

## CI/CD

| Workflow | Cuándo | Qué hace |
|---|---|---|
| `ci.yml` | En cada pull request | `./gradlew check` |
| `dev_ci_cd.yml` | Push a `dev` | Build, publica `ghcr.io/ing-sis-grupo10/printscript-service:dev` y actualiza el servicio en la VM de dev |
| `prod_ci_cd.yml` | Push a `prod` | Lo mismo con el tag `:prod` en la VM de prod |
