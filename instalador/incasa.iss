; INCASA · instalador de demostración (Inno Setup 6)
; Lo invoca crear-instalador.ps1 con /DOrigen /DSalida /DVersion /DIcono
#ifndef Version
  #define Version "3.0.0"
#endif

[Setup]
AppId={{7C1F4C2E-8E0A-4F5B-9A57-1C0A1E2B3C4D}
AppName=INCASA Sistema de Pesaje
AppVersion={#Version}
AppPublisher=Industria Centroamericana, S.A.
DefaultDirName={localappdata}\Programs\INCASA
DefaultGroupName=INCASA
PrivilegesRequired=lowest
OutputDir={#Salida}
OutputBaseFilename=INCASA-Setup-{#Version}
SetupIconFile={#Icono}
UninstallDisplayIcon={app}\INCASA.exe
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
DisableProgramGroupPage=yes

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "escritorio"; Description: "Crear un acceso directo en el Escritorio"; Flags: checkedonce

[Files]
Source: "{#Origen}\*"; DestDir: "{app}"; Flags: recursesubdirs ignoreversion

[Icons]
Name: "{group}\INCASA Sistema de Pesaje"; Filename: "{app}\INCASA.exe"
Name: "{group}\Como usar INCASA"; Filename: "{app}\COMO-USAR-INCASA.txt"
Name: "{group}\Desinstalar INCASA"; Filename: "{uninstallexe}"
Name: "{userdesktop}\INCASA"; Filename: "{app}\INCASA.exe"; Tasks: escritorio

[Run]
Filename: "{app}\INCASA.exe"; Description: "Abrir INCASA ahora"; Flags: nowait postinstall skipifsilent

[UninstallRun]
Filename: "taskkill"; Parameters: "/IM INCASA.exe /F"; Flags: runhidden; RunOnceId: "CerrarINCASA"
