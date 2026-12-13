# AppKaiju — versión de trabajo para EFT

Esta carpeta es una **copia** del ZIP estable EP5. No altera el original, GitHub ni los certificados de firma.

## Qué se preparó

- `backend/Dockerfile`: compilación y ejecución de Spring Boot Java 21 en contenedor independiente.
- `backend/src/main/resources/application-cloud.yml`: puerto dinámico (`PORT`) y escucha en `0.0.0.0` **solo** con perfil `cloud`.
- El backend cloud usa Spring Security sin sesión; `GET /health` y `GET /ready` son los únicos diagnósticos públicos. Su configuración completa está en `backend/README.md`.
- Android `eftRelease`: `com.example.appkaiju_grupo5.eft`, nombre **AppKaiju EFT**, conectado a `https://appkaiju-backend-production.up.railway.app/`.
- EFT pide el token dentro de la aplicación y lo conserva solamente en memoria. No se inyecta en Gradle, recursos, BuildConfig, preferencias, Room, archivos o SavedStateHandle.
- `debug`, `demoRelease` y `release` conservan su configuración anterior. No hay product flavors nuevos ni cambios en sus identificadores o destinos.
- Pruebas HTTPS, aislamiento por origen, corrección de credencial, configuración por variante y entrada oculta sin restauración.
- `EFT_Firmar_Release.ps1`: prepara `assembleEftRelease` con el JKS **que ya posees**, sin solicitar el token de API.

**Limitación de seguridad:** EFT evita incluir la credencial en el APK, pero una credencial usada en un dispositivo comprometido puede recuperarse de su memoria. Es una demostración académica temporal, sin datos sensibles, y no autenticación individual de usuarios. Nunca compartir el token ni mostrarlo en videos o logs. La variante `release` histórica conserva su mecanismo anterior y no debe confundirse con EFT.

## Paso 1 — Revisar sin nube en tu computador Windows

1. Extrae este ZIP a `Documentos/AppKaiju_EFT_Preparado`.
2. Abre esa carpeta (la que contiene `app`, `backend`, `gradlew.bat`) en Android Studio con **File > Open**.
3. Abre el terminal de Android Studio o PowerShell en la carpeta raíz.
4. Ejecuta el test de validaciones Android:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.appkaiju_grupo5.ProductoFormularioTest"
```

5. Para probar Spring Boot, desde la raíz:

```powershell
cd backend
.\mvnw.cmd clean verify
```

La suite backend utiliza PostgreSQL embebido e incluye pruebas locales y cloud.

Para verificar Android, desde la raíz y con el JDK 25 requerido por el proyecto:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:testEftReleaseUnitTest :app:lintEftRelease
```

La regresión de `demoRelease` requiere el certificado **público** anterior, mediante `KAIJU_DEMO_TLS_CERT`, y puede ejecutarse con `:app:testDemoReleaseUnitTest`. La variante demo continúa deshabilitada si ese certificado no está configurado. AGP crea explícitamente los componentes de pruebas unitarias para cada build type; los tests no ejecutan el script de firma ni requieren un JKS.

## Paso 2 — Publicar el backend con Railway (requiere acción en tu cuenta)

Se recomienda crear **un repositorio GitHub privado nuevo** para el backend de EFT; NO reemplazar el repositorio ni la versión estable de EP5.

1. Crea un repositorio privado vacío, por ejemplo `appkaiju-eft-backend` en tu GitHub.
2. Subir a ese repositorio **el contenido de la carpeta `backend`** de esta copia (su `pom.xml`, `Dockerfile`, `src/`, `.mvn/`, `mvnw`, etc.). No subir `.env`, `.jks`, `.p12` ni contraseñas.
3. En <https://railway.com/> abre **New Project > Database > PostgreSQL**. Anota el nombre real del servicio; en la guía se supone `Postgres`.
4. Agrega el servicio del backend desde GitHub. Si el repositorio incluye solo la carpeta backend, la raíz de construcción es `/`. Si subiste el proyecto completo, configura la raíz de construcción `/backend`.
5. En Variables del servicio backend agrega, sustituyendo `Postgres` por el nombre real si fuera otro:

```text
SPRING_PROFILES_ACTIVE=cloud
KAIJU_DB_URL=jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}
KAIJU_DB_USER=${{Postgres.PGUSER}}
KAIJU_DB_PASSWORD=${{Postgres.PGPASSWORD}}
KAIJU_API_TOKEN=[TOKEN_ALEATORIO_GENERADO_POR_TI]
```

Las expresiones `${{...}}` son referencias de Railway, **no** variables que se escriben en PowerShell. Comprueba que `Postgres` sea exactamente el nombre de tu servicio de base de datos.

Configura la credencial privadamente en Railway. No la escribas en comandos, archivos versionados, capturas, registros o esta guía. Para usar la app EFT, introduce el mismo valor de `KAIJU_API_TOKEN` en su entrada oculta; generar una credencial diferente no autentica contra el servidor existente.

6. En Settings > Networking del servicio backend, selecciona **Generate Domain** y usa el dominio HTTPS asignado.
7. Abre `https://TU-DOMINIO/health` en el navegador: debe responder `OK` cuando se encuentre en línea. Este endpoint no prueba por sí mismo el CRUD ni la base de datos.
8. Comprueba la API **con** token (el 401 sin token es correcto):

```powershell
$dominio = 'https://TU-DOMINIO/'
$seguro = Read-Host 'Token de la API' -AsSecureString
$token = [System.Net.NetworkCredential]::new('', $seguro).Password
Invoke-RestMethod -Uri "${dominio}api/v1/productos" -Headers @{ 'X-Kaiju-Token' = $token }
Remove-Variable token
```

Si falla el despliegue, revisa Deploy Logs en Railway. Verifica Java 21, variables de Postgres, Flyway y puerto PORT.

### Costo y persistencia

Railway ofrece planes y prueba sujetos a límites, plazos y consumo. Confirma los costos actuales en su web antes de activar servicios. El plan de prueba puede terminar; guarda evidencia y respaldos. **No subas datos reales** a esta demostración.

## Paso 3 — Usar la variante EFT y preparar una firma posterior

Selecciona **eftRelease** en Build Variants. Su URL HTTPS está fijada al backend Railway del EFT. Al abrir **Productos > Consultar servidor**, la aplicación solicita el token en una entrada de contraseña. El borrador de esa entrada no se restaura al recrear la actividad; una credencial ya aceptada permanece únicamente en la memoria del proceso. No se realiza la consulta sin credencial. Una credencial válida en formato habilita la solicitud; el backend verifica su valor.

Si el servidor responde `401` o `403`, la credencial se elimina de memoria y se solicita corregirla. Una respuesta tardía de una solicitud anterior no elimina un valor ya reemplazado. La corrección vuelve a consultar; nunca reenvía automáticamente una escritura rechazada, y conserva el borrador para una confirmación explícita. Al terminar el proceso se requiere introducir el token nuevamente.

El cliente solo envía la cabecera al esquema, host y puerto HTTPS configurados. No sigue redirecciones y mantiene la validación TLS del sistema. La confianza especial en el certificado localhost pertenece exclusivamente a `demoRelease`; EFT no la utiliza.

**Solo cuando se autorice generar una APK firmada**, utiliza el JKS existente de EP5 fuera del repositorio:

```powershell
.\EFT_Firmar_Release.ps1 -Keystore "$env:LOCALAPPDATA\AppKaiju\Firma\appkaiju-release.jks"
```

El script solicita únicamente las contraseñas del JKS mediante entrada oculta y ejecuta `:app:assembleEftRelease`, sin configuration cache, build cache ni daemon persistente para esa firma. Utiliza variables `KAIJU_EFT_SIGNING_*`, aísla las variables de las variantes anteriores y restaura el entorno y directorio originales al salir. **No copia ni modifica el JKS** ni pide, guarda o compila el token de API.

La salida esperada es `app/build/outputs/apk/eftRelease/app-eftRelease.apk`. El identificador `.eft` permite coexistir con debug/release y `.demo`, con almacenamiento Android separado. Las pruebas unitarias y lint no generan esa APK firmada. No ejecutar el script durante una revisión que solo autorice código y pruebas.

Si PowerShell bloquea el script, ejecuta una sola vez en esa sesión:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
```

Comprueba la firma del nuevo APK desde el SDK Android con `apksigner.bat verify --verbose --print-certs RUTA_APK`.

## Paso 4 — Requisitos audiovisuales EFT

Antes de grabar el video individual (máximo 15 minutos):

- Ejecutar la aplicación en Android Studio y mostrar funcionamiento en celular o emulador.
- Ejecutar backend y `GET /health`, luego CRUD real con token.
- Explicar MVVM, Material 3, StateFlow, Room/DAO, validaciones, animaciones, cámara y vibración.
- Mostrar Frankfurter, ejecutar una prueba unitaria, explicar firma del APK, GitHub/Trello y editar una validación real en una copia de trabajo.

**No afirmes que la nube o APK quedaron funcionando hasta que se verifiquen realmente.**
