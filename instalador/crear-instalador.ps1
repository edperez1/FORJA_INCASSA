# ============================================================================
#  INCASA · crea el instalador de demostración para Windows
#
#  Uso (PowerShell, en esta carpeta):   .\crear-instalador.ps1
#  Requiere SOLO en la PC que compila: JDK 21+ (con jpackage), Maven y pnpm.
#  Las PCs donde se instala NO necesitan nada: Java va dentro.
#
#  Resultado en instalador\salida\:
#    INCASA-Setup-3.0.0.exe   instalador (si hay Inno Setup o WiX)
#    INCASA-Portable-3.0.0.zip  siempre: descomprimir y doble clic en INCASA.exe
# ============================================================================
# Continue: java/mvn escriben avisos por stderr; los fallos se detectan con $LASTEXITCODE
$ErrorActionPreference = 'Continue'
$raiz    = Split-Path -Parent $PSScriptRoot
$aqui    = $PSScriptRoot
$salida  = Join-Path $aqui 'salida'
$trabajo = Join-Path $aqui 'trabajo'
$version = '3.1.0'      # versión del instalador (con KARDEX)
$versionJar = '3.0.0'   # versión del pom.xml

function Paso($t) { Write-Host "`n==> $t" -ForegroundColor Green }

# --- Localiza las herramientas aunque no estén en el PATH -------------------
function Buscar($nombre, $patrones) {
  $c = Get-Command $nombre -ErrorAction SilentlyContinue
  if ($c) { return $c.Source }
  foreach ($p in $patrones) {
    $h = Get-ChildItem $p -ErrorAction SilentlyContinue | Sort-Object FullName -Descending | Select-Object -First 1
    if ($h) { return $h.FullName }
  }
  return $null
}
$jdks = @("$env:JAVA_HOME\bin\jpackage.exe", "$env:ProgramFiles\Java\*\bin\jpackage.exe",
          "$env:ProgramFiles\Eclipse Adoptium\*\bin\jpackage.exe", "$env:ProgramFiles\Microsoft\jdk*\bin\jpackage.exe",
          "$env:USERPROFILE\.jdks\*\bin\jpackage.exe", "$env:ProgramFiles\Zulu\*\bin\jpackage.exe")
$JPACKAGE = Buscar 'jpackage' $jdks
if (-not $JPACKAGE) { throw 'No encuentro jpackage (JDK 21 o superior).' }
$env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $JPACKAGE)
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$MVN = Buscar 'mvn' @("$env:ProgramFiles\JetBrains\*\plugins\maven\lib\maven3\bin\mvn.cmd",
                      "$env:ProgramFiles\Apache\*\bin\mvn.cmd", "C:\apache-maven*\bin\mvn.cmd",
                      "$env:USERPROFILE\.m2\wrapper\dists\*\*\*\bin\mvn.cmd", "$env:ProgramFiles\Maven\*\bin\mvn.cmd")
if (-not $MVN) { throw 'No encuentro Maven (mvn).' }
$PNPM = Buscar 'pnpm' @("$env:APPDATA\npm\pnpm.cmd", "$env:LOCALAPPDATA\pnpm\pnpm.exe")
Write-Host "JDK     : $env:JAVA_HOME"
Write-Host "Maven   : $MVN"
Write-Host "pnpm    : $PNPM"
& "$env:JAVA_HOME\bin\java.exe" -version

Remove-Item $salida, $trabajo -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory $salida, $trabajo, "$trabajo\jar" | Out-Null

Paso '1/5 Frontend (pnpm build:java)'
Push-Location "$raiz\front"
# Vite directo con node: `pnpm run` puede quedarse esperando un «¿Reinstalar? (Y/n)».
$vite = Join-Path (Get-Location) 'node_modules\vite\bin\vite.js'
if ((Get-Command node -ErrorAction SilentlyContinue) -and (Test-Path $vite)) {
  $null | node $vite build --outDir ..\backend\src\main\resources\static --emptyOutDir
  if ($LASTEXITCODE) { throw 'Falló el build del frontend' }
} else {
  Write-Host '   Sin node/vite: uso el frontend ya compilado en backend/src/main/resources/static' -ForegroundColor Yellow
}
Pop-Location

Paso '2/5 Backend + pruebas (mvn package)'
Push-Location "$raiz\backend"
# Sin conexión (-o): todas las dependencias ya están en ~/.m2. Así un repositorio
# remoto lento o caído no deja la compilación colgada. Si falta algo, se reintenta en línea.
$null | & $MVN -B -o package
if ($LASTEXITCODE) {
  Write-Host '   Reintentando con conexión a internet…' -ForegroundColor Yellow
  $null | & $MVN -B package
}
if ($LASTEXITCODE) { throw 'Falló mvn package (revisa las pruebas)' }
Pop-Location
Copy-Item "$raiz\backend\target\pesaje-$versionJar.jar" "$trabajo\jar\"

Paso '3/5 Icono'
# Icono FORJA (yunque amarillo sobre verde profundo), ya preparado en varios tamaños.
Copy-Item "$aqui\icono-forja.ico" "$trabajo\incasa.ico"

Paso '4/5 Aplicación con Java incluido (jpackage)'
$opcionesJava = @('-Dincasa.escritorio=true', '-Dspring.profiles.active=escritorio', '-Xmx512m', '-Dfile.encoding=UTF-8')
$comun = @(
  '--name', 'INCASA', '--app-version', $version,
  '--vendor', 'Industria Centroamericana, S.A.',
  '--description', 'INCASA - Sistema de Pesaje y KARDEX (demostracion)',
  '--input', "$trabajo\jar", '--main-jar', "pesaje-$versionJar.jar",
  '--icon', "$trabajo\incasa.ico",
  '--jlink-options', '--strip-debug --no-man-pages --no-header-files'
)
foreach ($o in $opcionesJava) { $comun += @('--java-options', $o) }

& $JPACKAGE --type app-image --dest "$trabajo\imagen" @comun
if ($LASTEXITCODE) { throw 'Falló jpackage' }

Copy-Item "$aqui\COMO-USAR-INCASA.txt" "$trabajo\imagen\INCASA\"
# ZipFile de .NET (y no Compress-Archive): rutas con «/», que abre cualquier descompresor
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory("$trabajo\imagen", "$salida\INCASA-Portable-$version.zip", 'Optimal', $false)
Write-Host "   Portable: $salida\INCASA-Portable-$version.zip"

Paso '5/5 Instalador'
$iscc = @("${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe", "$env:ProgramFiles\Inno Setup 6\ISCC.exe",
          "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($iscc) {
  & $iscc "/DOrigen=$trabajo\imagen\INCASA" "/DSalida=$salida" "/DVersion=$version" "/DIcono=$trabajo\incasa.ico" "$aqui\incasa.iss"
  if ($LASTEXITCODE) { throw 'Falló Inno Setup' }
} elseif (Get-Command wix -ErrorAction SilentlyContinue) {
  & $JPACKAGE --type exe --dest $salida @comun --win-menu --win-shortcut --win-per-user-install `
           --win-dir-chooser --win-upgrade-uuid 7c1f4c2e-8e0a-4f5b-9a57-1c0a1e2b3c4d
  if ($LASTEXITCODE) { throw 'Falló jpackage --type exe' }
} else {
  Write-Host '   No hay Inno Setup ni WiX: sólo se generó el ZIP portable.' -ForegroundColor Yellow
}

Remove-Item $trabajo -Recurse -Force
Paso 'Listo'
Get-ChildItem $salida | Format-Table Name, @{n='MB';e={[math]::Round($_.Length/1MB,1)}}
