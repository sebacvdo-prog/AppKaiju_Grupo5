# Kaiju Inventory API

Microservicio de inventario para AppKaiju. Usa Java 21, Spring Boot, Spring Web MVC, Spring Data JPA, Bean Validation, PostgreSQL y Flyway. El proyecto Maven en esta carpeta se compila de forma independiente del módulo Android.

La [guía de evaluación en el emulador](../docs/demo-usb-ep4.md) describe cómo arrancar una instancia HTTPS independiente en el puerto `8443` con la base `kaiju_inventory_demo`. Android la alcanza mediante `adb reverse`.

## Preparar PostgreSQL en Windows

Usa una instancia de PostgreSQL disponible. Para configurar una instancia local, consulta el [instalador de PostgreSQL para Windows](https://www.postgresql.org/download/windows/). La suite automatizada usa PostgreSQL temporal y puede ejecutarse antes de configurar una instancia para el servidor.

En PowerShell, con el JDK 21 configurado mediante `JAVA_HOME`, comprueba la versión y entra al proyecto Maven desde la raíz del repositorio.

~~~powershell
java -version
Set-Location backend
.\mvnw.cmd -v
~~~

Para preparar una base local nueva, abre psql con un usuario administrador de PostgreSQL. Si `psql` no está en PATH, puedes abrir SQL Shell (psql) desde el menú de Windows.

~~~powershell
psql -h localhost -U postgres -d postgres
~~~

~~~sql
CREATE ROLE kaiju LOGIN;
\password kaiju
CREATE DATABASE kaiju_inventory OWNER kaiju;
\q
~~~

Configura la conexión en la misma sesión de PowerShell que iniciará Spring Boot. [.env.example](.env.example) muestra los nombres y valores de referencia. PowerShell necesita que las variables se asignen como se muestra abajo.

~~~powershell
$env:KAIJU_DB_URL = 'jdbc:postgresql://localhost:5432/kaiju_inventory'
$env:KAIJU_DB_USER = 'kaiju'
$clave = Read-Host 'Contraseña del usuario de PostgreSQL' -AsSecureString
$env:KAIJU_DB_PASSWORD = [pscredential]::new($env:KAIJU_DB_USER, $clave).GetNetworkCredential().Password

.\mvnw.cmd spring-boot:run
~~~

Flyway aplica la migración V1 al iniciar y Hibernate valida el esquema. El servidor escucha por defecto en `127.0.0.1:8080`. Para otro puerto local, establece `SERVER_PORT` antes de arrancar. Los endpoints de esta etapa están previstos para pruebas locales.

## Autenticación en el perfil cloud

Activa `SPRING_PROFILES_ACTIVE=cloud` en el hosting. Este perfil requiere `KAIJU_API_TOKEN`,
un secreto aleatorio base64url de 32 a 128 caracteres; la aplicación no arranca si falta o tiene
un formato inválido. Cada solicitud debe enviarlo en una única cabecera `X-Kaiju-Token`.
No guardes el secreto en archivos versionados ni lo muestres en logs o grabaciones.

Spring Security protege todos los endpoints; únicamente `GET /health` y `GET /ready` son públicos.
La autenticación no utiliza sesiones, cookies, formularios ni HTTP Basic. Sin token o con uno
incorrecto se responde `401`. `StrictHttpFirewall` conserva sus restricciones predeterminadas
y rechaza con `400` las rutas ambiguas, incluidos los segmentos con punto y coma, aun con token válido.
El token compartido es una protección temporal para la demostración académica, no autenticación de usuarios.

Sin el perfil `cloud`, el desarrollo local y la demostración EP5 conservan el acceso sin token.
La suite incluye pruebas HTTP con `cloud`, PostgreSQL temporal y comprobaciones de que las
solicitudes rechazadas no insertan productos. Los tokens de prueba se generan durante la ejecución.

## Configuración independiente en Railway

La configuración local de `application.yml` se conserva. Con `cloud`, `application-cloud.yml`
exige `KAIJU_DB_URL`, `KAIJU_DB_USER` y `KAIJU_DB_PASSWORD`. Si falta cualquiera o está vacía,
el arranque falla antes de crear el datasource o ejecutar Flyway; el error identifica el nombre
de la variable y nunca su valor. No hay URL predeterminada de localhost en cloud.

Usa [.env.cloud.example](.env.cloud.example) como plantilla para **Variables > RAW Editor**
del servicio backend. No contiene credenciales reales y requiere completar el token privadamente.
Spring Boot no carga archivos `.env` automáticamente: las variables deben existir en el entorno
del proceso. Las referencias `${{...}}` de la plantilla solo las interpreta Railway.

| Variable del backend | Configuración |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `cloud` |
| `KAIJU_DB_URL` | `jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}` |
| `KAIJU_DB_USER` | `${{Postgres.PGUSER}}` |
| `KAIJU_DB_PASSWORD` | `${{Postgres.PGPASSWORD}}` |
| `KAIJU_API_TOKEN` | Secreto aleatorio base64url, de 32 a 128 caracteres, definido privadamente |
| `PORT` | Lo proporciona Railway; no fijarlo a `8080` |

Sustituye `Postgres` por el nombre exacto de tu servicio. Backend y PostgreSQL deben pertenecer
al mismo entorno del proyecto Railway. Comprueba que `PGHOST` corresponda al nombre privado
`*.railway.internal`; utiliza esa conexión interna sin habilitar un proxy TCP público para la base.
La URL debe empezar por `jdbc:postgresql:`: este backend no transforma `DATABASE_URL`
ni toma automáticamente las variables `PG*` como configuración Spring.
Consulta la [conexión oficial a PostgreSQL en Railway](https://docs.railway.com/databases/postgresql).

Si el repositorio incluye Android y backend, establece **Root Directory `/backend`** en el servicio.
Si contiene solamente el contenido de esta carpeta, usa `/`. El contexto Docker debe contener
`pom.xml`, `src/` y `Dockerfile` directamente en su raíz. Véase
[Root Directory para monorepos](https://docs.railway.com/deployments/monorepo).

La imagen establece `SPRING_PROFILES_ACTIVE=cloud` por defecto. Solo anularlo explícitamente
para un entorno controlado, por ejemplo mediante `-e SPRING_PROFILES_ACTIVE=local` al ejecutar
Docker localmente; ese modo no debe utilizarse para publicar el inventario. El perfil cloud
escucha en `0.0.0.0` y usa `PORT`, con `8080` como alternativa para una ejecución cloud controlada
fuera de Railway. No importar `SERVER_ADDRESS` ni `SERVER_PORT` de `.env.example`: esas variables
locales tienen prioridad y sobrescribirían la escucha/puerto cloud.

## Diagnóstico de proceso y disponibilidad

| Solicitud sin token | Resultado |
|---|---|
| `GET /health` | `200`, cuerpo `OK`: el proceso responde; no consulta la base |
| `GET /ready` | `200`, cuerpo `READY`, si una conexión JDBC a PostgreSQL es válida |
| `GET /ready` con PostgreSQL inaccesible | `503`, cuerpo `NOT_READY`, sin detalles internos |
| Otros métodos o rutas de diagnóstico | Requieren autenticación en cloud |

`/ready` utiliza una conexión por comprobación y no modifica datos. Sus respuestas no se almacenan
en caché. Cloud limita la espera de una conexión Hikari a 3 segundos y la validación del pool a
1 segundo; la comprobación JDBC de `/ready` usa un timeout de 2 segundos.
Un fallo de PostgreSQL durante el arranque puede impedir que Flyway/Hibernate inicialicen la aplicación;
el `503` se comprueba para una caída de la base después del arranque.

Configura **Healthcheck Path `/ready`** en Railway para comprobar la base antes de activar un despliegue.
El healthcheck de Railway actúa durante el despliegue; no sustituye a un monitor continuo.
Consulta [Healthchecks de Railway](https://docs.railway.com/deployments/healthchecks).

## Compilar y probar

Desde `backend/`, ejecuta el siguiente comando con JDK 21. El wrapper prepara Maven en la primera ejecución. La suite inicia PostgreSQL embebido en un puerto dinámico, ejecuta Flyway y envía solicitudes HTTP al servidor Spring Boot. En Windows está prevista para x64. La base temporal se cierra al terminar.

~~~powershell
.\mvnw.cmd -B verify
~~~

El JAR ejecutable queda en `target/kaiju-inventory-api-0.1.0-SNAPSHOT.jar` y los resultados de Surefire en `target/surefire-reports`. Para ejecutar el JAR, utiliza las mismas variables de base de datos.

~~~powershell
& "$env:JAVA_HOME\bin\java.exe" -jar .\target\kaiju-inventory-api-0.1.0-SNAPSHOT.jar
~~~

Windows puede bloquear un JAR que todavía está en ejecución. Para empaquetar otra instancia sin detenerla, usar `-Dkaiju.build.directory` con una ruta de salida distinta. La [guía de demostración](../docs/demo-usb-ep4.md#preparación-inicial-en-windows) usa este procedimiento para generar un JAR independiente.

### Verificar antes de desplegar

Desde `backend/`, con JDK 21 y Docker disponible:

~~~powershell
.\mvnw.cmd -B verify
if ($LASTEXITCODE -ne 0) { throw 'Las pruebas fallaron; detener la preparación.' }
docker build -t appkaiju-eft-backend .
if ($LASTEXITCODE -ne 0) { throw 'La imagen no se construyó correctamente.' }
~~~

El Dockerfile también ejecuta `mvn -B -ntp verify`, sin omitir pruebas ni ignorar su código de salida.
La etapa de compilación usa un usuario sin privilegios porque `initdb` del PostgreSQL embebido
no permite ejecutarse como root. Un fallo de compilación o pruebas detiene la construcción.
La construcción necesita acceso a Maven Central para descargar dependencias y binarios de prueba;
no necesita las credenciales PostgreSQL o el token reales de Railway.

La suite comprueba configuración cloud obligatoria, escucha y puerto, autenticación, firewall,
CRUD local y disponibilidad. Una prueba detiene su PostgreSQL temporal y verifica `503` en `/ready`,
`200` en `/health` y `401` en el inventario sin token. Al terminar se cierran las instancias temporales.

`.gitignore` y `.dockerignore` excluyen archivos de entorno con secretos, llaves de firma/TLS,
credenciales y respaldos. Solo las plantillas `.env.example` y `.env.cloud.example` se conservan.
No incluir secretos en el Dockerfile, argumentos de construcción, repositorio o salida de pruebas.

## API

| Método | Ruta | Respuesta |
|---|---|---|
| GET | `/api/v1/productos` | `200`. Página con `productos`, `pagina`, `tamano`, `totalProductos` y `totalPaginas`. `pagina` empieza en 0, `tamano` predeterminado es 20 y admite de 1 a 100. El orden es por UUID. Usa `incluirArchivados=true` para incluir archivados. |
| GET | `/api/v1/productos/{uuid}` | `200` con `ETag`. Devuelve `404` para un UUID inexistente o archivado. |
| POST | `/api/v1/productos` | `201` con `Location` y `ETag`. Recibe `uuid`, `nombre`, `categoria`, `ubicacion`, `stock` y `stockMinimo`. Conserva el mismo UUID al reintentar la misma alta. |
| PUT | `/api/v1/productos/{uuid}` | `200` con `ETag`. Requiere `If-Match` y recibe `nombre`, `categoria`, `ubicacion`, `stock` y `stockMinimo`. |
| DELETE | `/api/v1/productos/{uuid}` | `204`. Requiere `If-Match`. Marca el registro como archivado y conserva sus datos. |
| POST | `/api/v1/productos/{uuid}/ajustes-stock` | `200` con `ETag`. Recibe `operacionId` y `delta`. Devuelve `uuid`, `operacionId`, `delta`, `stock` y `version` del ajuste. |

El stock y el mínimo son enteros entre 0 y 2.147.483.647. Un delta debe ser un entero distinto de cero y su saldo resultante debe quedar dentro del mismo rango. Nombre, categoría y ubicación son obligatorios. Las respuestas de producto contienen `version` y `archivado`.

Usa el `ETag` devuelto por el servidor, incluidas las comillas, en `If-Match`. Un valor ausente devuelve `428`. Una versión antigua devuelve `412`. Los errores de formato o validación devuelven `400`. Un UUID de alta reutilizado con otros datos, un `operacionId` reutilizado en el mismo producto con otro delta o un saldo imposible devuelven `409`.

Si se repite un alta o un ajuste con los mismos datos, la API devuelve el recibo original. Su stock y versión corresponden a esa operación. Para obtener la revisión actual, usa GET.

### Probar desde otra ventana de PowerShell

~~~powershell
$base = 'http://127.0.0.1:8080/api/v1/productos'
$uuid = [guid]::NewGuid().ToString()
$producto = @{
    uuid = $uuid
    nombre = 'Linterna'
    categoria = 'Herramientas'
    ubicacion = 'Estante A-01'
    stock = 5
    stockMinimo = 2
}
$alta = Invoke-WebRequest -UseBasicParsing -Method Post -Uri $base -ContentType 'application/json' -Body ($producto | ConvertTo-Json)
$alta.StatusCode
Invoke-RestMethod -Uri "$base/$uuid"

$ajuste = @{ operacionId = [guid]::NewGuid().ToString(); delta = -1 }
Invoke-RestMethod -Method Post -Uri "$base/$uuid/ajustes-stock" -ContentType 'application/json' -Body ($ajuste | ConvertTo-Json)
~~~

## Estructura

- `producto/controller` expone el contrato HTTP.
- `producto/dto` define entradas, respuestas y validaciones.
- `producto/service` aplica reglas de stock, concurrencia e idempotencia en transacciones.
- `producto/entity` y `producto/repository` modelan el inventario y los recibos con JPA.
- `error` devuelve errores HTTP mediante Problem Details.
- `src/main/resources/db/migration` contiene el esquema versionado de PostgreSQL.
