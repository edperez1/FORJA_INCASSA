# Instalación y configuración

## Requisitos y compilación

Java 21 o superior, Maven, Node/npm para compilar el frontend y SQL Server configurado según `backend/README.md`. jSerialComm 2.11.4 se incorpora al JAR mediante Maven. El usuario que ejecuta Java debe poder abrir el dispositivo; no es necesario ejecutar INCASA como administrador por defecto.

Desde la raíz del proyecto, en PowerShell:

```powershell
Push-Location front
npm.cmd test
npm.cmd run build:java
Pop-Location
Push-Location backend
mvn -B -o '-Dincasa.build.directory=target-incasa2' package
Pop-Location
```

El resultado es `backend/target-incasa2/pesaje-3.0.0.jar`, con el frontend y el backend actuales en el mismo JAR. INCASA2 usa exclusivamente este artefacto y no cae al JAR anterior si falta. Flyway aplica V4 al iniciar contra una base aún en V3; respalde la base con el procedimiento habitual antes de desplegar. No se necesita ni se debe reinicializar la base.

## Arranque

Ejecute `Iniciar-INCASA2.bat`. Si ya hay una instancia INCASA del proyecto usando otro JAR, pide confirmación antes de cerrarla para iniciar el paquete INCASA2; los pesajes ya guardados permanecen en SQL Server, pero cierre cualquier formulario sin guardar antes de confirmar. No termina procesos ajenos ni servicios no identificados. Abre `http://localhost:8080/app.html` cuando la API está lista.

La contraseña de SQL Server se solicita de forma oculta si no está en `INCASA_DB_CLAVE`. Se transmite al hijo Java mediante el entorno, nunca dentro de la línea de comandos. Los logs se guardan en `logs/`. Un fallo de SQL Server aparece en esos logs y puede impedir el arranque; un fallo exclusivo de báscula no lo impide.

Para comprobar los prerrequisitos sin iniciar el backend:

```powershell
.\Iniciar-INCASA.ps1 -VersionNueva -SoloComprobar
```

Si una política de la organización impide ejecutar scripts, utilice el procedimiento aprobado por su administrador o ejecute `java -jar target-incasa2/pesaje-3.0.0.jar` desde `backend`, con las variables de base ya configuradas. No es necesario desactivar el sandbox ni cambiar permisos globales de Windows.

## Variables y valores iniciales

| Variable | Valor inicial | Uso |
|---|---|---|
| INCASA_PUERTO_SERIE | AUTO | Un único adaptador USB; si hay varios se selecciona desde Administración |
| INCASA_BASCULA_SIMULAR | false | Solo true para formación con simulador backend; no lee hardware |
| INCASA_ACEPTAR_SIMULADOR | false | Mantener false en planta |
| INCASA_DB_URL | Configuración existente | Conexión SQL Server |
| INCASA_DB_USUARIO | Configuración existente | Cuenta SQL Server |
| INCASA_DB_CLAVE | Sin valor incorporado | Secreto de SQL Server |

Los parámetros guardados en Administración tienen prioridad sobre el puerto inicial de entorno. No se utiliza un archivo de contraseñas nuevo.

## Administración → Báscula

El permiso GESTIONAR_CATALOGOS permite ver puertos detectados, configurar, guardar y probar, reconectar, desconectar y revisar diagnóstico. PESAR permite capturar; no permite cambiar la conexión.

Valores provisionales: 9600 baudios, 8 bits, sin paridad, un bit de parada, sin control de flujo, terminador AUTO (CR/LF/CRLF), parser AUTO (formatos admitidos y expresión configurable), unidad kg, código estable ST, espera 3000 ms y reconexión 5000 ms. **No son parámetros certificados del Hiweight X10**: deben ajustarse según el equipo. Véase `11-CONEXION-USB-X10-Y-PERFIL-INICIAL.md`.

Paridad: 0 ninguna, 1 impar, 2 par, 3 marca, 4 espacio. Parada jSerialComm: 1 un bit, 2 un bit y medio, 3 dos bits. Control de flujo disponible: ninguno, RTS/CTS o XON/XOFF.

«Guardar y probar conexión» valida y persiste los parámetros en `bascula_conexion`, invalida las lecturas anteriores y reinicia el enlace. «Desconectar» dura hasta reconectar o reiniciar el servidor; no cambia los parámetros guardados. El diagnóstico se actualiza cada dos segundos sin reemplazar lo que se está editando.

Endpoints autenticados: GET `/api/bascula/serie`, PUT sobre la misma ruta, POST `/reconectar` o `/desconectar`. GET `/api/bascula/serie/estado` requiere PESAR y no incluye las tramas técnicas.
