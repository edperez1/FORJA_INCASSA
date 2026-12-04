param([switch]$SoloComprobar, [switch]$VersionNueva)
$ErrorActionPreference = 'Stop'
function Test-Incasa {
    try {
        $estadoIncasa = Invoke-RestMethod -Uri 'http://localhost:8080/api/auth/estado' -TimeoutSec 2
        return $estadoIncasa.PSObject.Properties.Name -contains 'requiereConfiguracion'
    } catch { return $false }
}
try {
    $javaIncasa = Get-Command java -ErrorAction Stop
    if ($VersionNueva) {
        $jarIncasa = Join-Path $PSScriptRoot 'backend\target-incasa2\pesaje-3.0.0.jar'
    } else {
        # KARDEX: si existe el paquete con el KARDEX (target-incasa2) se usa ese.
        $jarIncasa = Join-Path $PSScriptRoot 'backend\target-incasa2\pesaje-3.0.0.jar'
        if (-not (Test-Path -LiteralPath $jarIncasa)) { $jarIncasa = Join-Path $PSScriptRoot 'backend\target-panel\pesaje-3.0.0.jar' }
        if (-not (Test-Path -LiteralPath $jarIncasa)) { $jarIncasa = Join-Path $PSScriptRoot 'backend\target\pesaje-3.0.0.jar' }
    }
    if (-not (Test-Path -LiteralPath $jarIncasa)) {
        if ($VersionNueva) { throw 'No existe el paquete INCASA2 actualizado. La compilacion no se ha completado; vuelva a ejecutar este iniciador cuando el paquete este listo.' }
        throw 'No existe el JAR. Compile primero el frontend para Java y ejecute mvn package en backend.'
    }
    if (Test-Incasa) {
        try {
            $paginaIncasa = Invoke-WebRequest -UseBasicParsing -Uri 'http://localhost:8080/app.html' -TimeoutSec 5
        } catch {
            throw 'INCASA ya esta abierto, pero no responde correctamente. Cierre su ventana de backend y vuelva a ejecutar este iniciador. No se ha terminado ningun proceso.'
        }
        if ($VersionNueva) {
            $conexionesIncasa = @(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)
            $idProcesoIncasa = $conexionesIncasa | Select-Object -First 1 -ExpandProperty OwningProcess
            $procesoActualIncasa = if ($idProcesoIncasa) { Get-CimInstance Win32_Process -Filter "ProcessId = $idProcesoIncasa" -ErrorAction SilentlyContinue }
            $rutaJarActualIncasa = $null
            if ($procesoActualIncasa -and $procesoActualIncasa.CommandLine -match '(?i)-jar\s+"([^\"]+\.jar)"') {
                $rutaJarActualIncasa = [IO.Path]::GetFullPath($Matches[1])
            }
            $jarSolicitadoIncasa = [IO.Path]::GetFullPath($jarIncasa)
            $jarActualEsNuevoIncasa = $rutaJarActualIncasa -and [string]::Equals($rutaJarActualIncasa, $jarSolicitadoIncasa, [StringComparison]::OrdinalIgnoreCase)
            if (-not $jarActualEsNuevoIncasa) {
                $jarsAnterioresIncasa = @(
                    [IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'backend\target-panel\pesaje-3.0.0.jar')),
                    [IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'backend\target\pesaje-3.0.0.jar'))
                )
                $procesoAnteriorReconocidoIncasa = $rutaJarActualIncasa -and ($jarsAnterioresIncasa -contains $rutaJarActualIncasa)
                if (-not $procesoAnteriorReconocidoIncasa) {
                    throw 'El puerto 8080 lo usa otro proceso o no pude identificar de forma segura la instancia anterior de INCASA. No se ha cerrado ningun proceso.'
                }
                if ($SoloComprobar) {
                    throw 'INCASA2 esta compilado, pero otra compilacion de INCASA sigue ocupando el puerto 8080.'
                }
                Write-Host 'La instancia actual usa el paquete anterior. Para cargar INCASA2 se reiniciara solo ese backend. Los pesajes guardados permanecen en SQL Server; cierre cualquier formulario sin guardar antes de continuar.' -ForegroundColor Yellow
                $respuestaReinicioIncasa = Read-Host 'Escriba S para iniciar INCASA2, o cualquier otra tecla para cancelar'
                if ($respuestaReinicioIncasa -notmatch '^(?i:s|si)$') { throw 'Reinicio cancelado. INCASA sigue ejecutandose sin cambios.' }
                Stop-Process -Id $idProcesoIncasa -ErrorAction Stop
                for ($esperaIncasa = 0; $esperaIncasa -lt 15 -and (Test-Incasa); $esperaIncasa++) { Start-Sleep -Seconds 1 }
                if (Test-Incasa) { throw 'La instancia anterior de INCASA no termino. No se iniciara una segunda bascula ni otro backend.' }
            }
        }
        if (Test-Incasa) {
        if ($paginaIncasa.Content -notmatch 'id="estado-bascula"' -or $paginaIncasa.Headers['X-INCASA-UI'] -ne 'bascula-x10-usb-v3') {
            throw 'Hay una version anterior de INCASA activa. Cierre su ventana de backend y vuelva a ejecutar este iniciador para cargar el panel actualizado. No se ha terminado ningun proceso.'
        }
        Write-Host 'INCASA ya funciona en http://localhost:8080/app.html'
        if (-not $SoloComprobar) { Start-Process 'http://localhost:8080/app.html?lanzador=bascula-x10-usb-v3' }
        exit 0
        }
    }
    $clienteIncasa = [Net.Sockets.TcpClient]::new()
    try {
        $conexionIncasa = $clienteIncasa.ConnectAsync('localhost', 8080)
        $ocupadoIncasa = $conexionIncasa.Wait(500) -and $clienteIncasa.Connected
    } catch { $ocupadoIncasa = $false } finally { $clienteIncasa.Dispose() }
    if ($ocupadoIncasa) { throw 'El puerto 8080 pertenece a otro servicio. No se ha terminado ningun proceso; cierre ese servicio o cambie server.port.' }
    if ($SoloComprobar) { Write-Host 'Java disponible, JAR encontrado y puerto 8080 libre.'; exit 0 }

    $claveIntroducidaIncasa = $false
    if ([string]::IsNullOrWhiteSpace($env:INCASA_DB_CLAVE)) {
        $secretoIncasa = Read-Host 'Contrasena de SQL Server' -AsSecureString
        $punteroIncasa = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secretoIncasa)
        try { $env:INCASA_DB_CLAVE = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($punteroIncasa) }
        finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($punteroIncasa); $secretoIncasa.Dispose() }
        $claveIntroducidaIncasa = $true
    }
    $logsIncasa = Join-Path $PSScriptRoot 'logs'
    New-Item -ItemType Directory -Path $logsIncasa -Force | Out-Null
    $marcaIncasa = Get-Date -Format 'yyyyMMdd-HHmmss'
    $salidaIncasa = Join-Path $logsIncasa "incasa-$marcaIncasa.log"
    $errorIncasa = Join-Path $logsIncasa "incasa-$marcaIncasa-error.log"
    try {
        $procesoIncasa = Start-Process -FilePath $javaIncasa.Source -ArgumentList '-jar', ('"{0}"' -f $jarIncasa) `
            -WorkingDirectory (Join-Path $PSScriptRoot 'backend') -PassThru -WindowStyle Hidden `
            -RedirectStandardOutput $salidaIncasa -RedirectStandardError $errorIncasa
    } finally { if ($claveIntroducidaIncasa) { Remove-Item Env:INCASA_DB_CLAVE -ErrorAction SilentlyContinue } }
    Write-Host 'Esperando INCASA y SQL Server. La bascula no es necesaria para arrancar.'
    for ($intentoIncasa = 0; $intentoIncasa -lt 60; $intentoIncasa++) {
        if (Test-Incasa) {
            Write-Host "INCASA listo. PID: $($procesoIncasa.Id). Logs: $salidaIncasa"
            Start-Process 'http://localhost:8080/app.html?lanzador=bascula-x10-usb-v3'
            exit 0
        }
        if ($procesoIncasa.HasExited) { throw "El backend termino antes de estar listo. Revise SQL Server y los logs: $salidaIncasa y $errorIncasa" }
        Start-Sleep -Seconds 1
    }
    throw "El backend sigue iniciando. Revise SQL Server y los logs: $salidaIncasa y $errorIncasa. No se ha terminado el proceso."
} catch { Write-Host "ERROR: $($_.Exception.Message)" -ForegroundColor Red; exit 1 }
