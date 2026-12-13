param(
    [Parameter(Mandatory = $true)][string]$Keystore,
    [string]$AliasFirma = 'appkaiju-release',
    [string]$ApiUrl = 'https://appkaiju-backend-production.up.railway.app/'
)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
if ($ApiUrl.TrimEnd('/') -ne 'https://appkaiju-backend-production.up.railway.app') {
    throw 'La variante EFT utiliza exclusivamente el origen HTTPS configurado de Railway.'
}
if (-not (Test-Path -LiteralPath $Keystore -PathType Leaf)) { throw 'No existe el JKS indicado.' }
$almacen = (Resolve-Path -LiteralPath $Keystore).Path
if ($almacen.StartsWith($raiz.TrimEnd('\') + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'El JKS debe permanecer fuera del proyecto.'
}

function Leer-Clave([string]$mensaje) {
    $segura = Read-Host $mensaje -AsSecureString
    return [System.Net.NetworkCredential]::new('', $segura).Password
}

$variables = @(
    'KAIJU_EFT_SIGNING_STORE_FILE', 'KAIJU_EFT_SIGNING_STORE_PASSWORD',
    'KAIJU_EFT_SIGNING_KEY_ALIAS', 'KAIJU_EFT_SIGNING_KEY_PASSWORD',
    'KAIJU_RELEASE_API_BASE_URL', 'KAIJU_RELEASE_API_TOKEN', 'KAIJU_DEMO_TLS_CERT',
    'KAIJU_SIGNING_STORE_FILE', 'KAIJU_SIGNING_STORE_PASSWORD',
    'KAIJU_SIGNING_KEY_ALIAS', 'KAIJU_SIGNING_KEY_PASSWORD'
)
$anteriores = @{}
foreach ($variable in $variables) { $anteriores[$variable] = [Environment]::GetEnvironmentVariable($variable, 'Process') }
$ubicacionAnterior = Get-Location
try {
    Set-Location -LiteralPath $raiz
    # No se pasa ninguna credencial de API a Gradle; tampoco se hereda la de release.
    foreach ($variable in $variables) { [Environment]::SetEnvironmentVariable($variable, $null, 'Process') }
    $env:KAIJU_EFT_SIGNING_STORE_FILE = $almacen
    $env:KAIJU_EFT_SIGNING_STORE_PASSWORD = Leer-Clave 'Contraseña del JKS existente (entrada oculta)'
    $env:KAIJU_EFT_SIGNING_KEY_ALIAS = $AliasFirma
    $env:KAIJU_EFT_SIGNING_KEY_PASSWORD = Leer-Clave 'Contraseña de la clave del JKS (entrada oculta)'

    Write-Host 'Compilando eftRelease con el JKS existente. El token se solicitará dentro de la aplicación.'
    & .\gradlew.bat :app:assembleEftRelease --no-configuration-cache --no-build-cache --no-daemon
    if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación de EFT.' }
    $apk = Join-Path $raiz 'app\build\outputs\apk\eftRelease\app-eftRelease.apk'
    if (-not (Test-Path -LiteralPath $apk)) { throw 'No se encontró el APK EFT esperado.' }
    Write-Host "APK generado: $apk"
    Write-Host 'Verifica la firma con apksigner antes de cualquier entrega autorizada.'
} finally {
    foreach ($variable in $variables) {
        [Environment]::SetEnvironmentVariable($variable, $anteriores[$variable], 'Process')
    }
    Set-Location -LiteralPath $ubicacionAnterior.Path
}
