param(
    [string]$JavaHome = "C:\Program Files\Java\jdk-17"
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

if (-not (Test-Path "$JavaHome\bin\jpackage.exe")) {
    throw "No se encontro jpackage.exe en '$JavaHome\bin'. Ajusta -JavaHome."
}

$env:JAVA_HOME = $JavaHome
$env:PATH = "$JavaHome\bin;$env:PATH"

Write-Host "[1/4] Compilando proyecto y copiando dependencias..." -ForegroundColor Cyan
& .\mvnw.cmd -B clean package -DskipTests
if ($LASTEXITCODE -ne 0) { throw "Fallo mvnw package" }

$inputDir = "target\jpackage-input"
New-Item -ItemType Directory -Force -Path $inputDir | Out-Null
& .\mvnw.cmd -B dependency:copy-dependencies "-DoutputDirectory=$inputDir" -DincludeScope=runtime
if ($LASTEXITCODE -ne 0) { throw "Fallo dependency:copy-dependencies" }
Copy-Item "target\frontend-1.0-SNAPSHOT.jar" "$inputDir\frontend-1.0-SNAPSHOT.jar" -Force

Write-Host "[2/4] Generando ejecutable nativo TicketHub.exe con jpackage..." -ForegroundColor Cyan
$jpackageOut = "target\jpackage"
if (Test-Path $jpackageOut) { Remove-Item -Recurse -Force $jpackageOut }
& "$JavaHome\bin\jpackage.exe" `
    --type app-image `
    --name "TicketHub" `
    --app-version "1.0.0" `
    --vendor "CyberLeek" `
    --description "TicketHub - Sistema de Boletos" `
    --icon "packaging\tickethub.ico" `
    --input $inputDir `
    --main-jar "frontend-1.0-SNAPSHOT.jar" `
    --main-class "com.cyberleek.frontend.Launcher" `
    --dest $jpackageOut
if ($LASTEXITCODE -ne 0) { throw "Fallo jpackage" }

Write-Host "[3/4] Buscando Inno Setup (ISCC.exe)..." -ForegroundColor Cyan
$isccCandidates = @(
    (Get-Command "ISCC.exe" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -ErrorAction SilentlyContinue),
    "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe",
    "C:\Program Files (x86)\Inno Setup 6\ISCC.exe",
    "C:\Program Files\Inno Setup 6\ISCC.exe"
) | Where-Object { $_ -and (Test-Path $_) }

$iscc = $isccCandidates | Select-Object -First 1
if (-not $iscc) {
    throw "No se encontro ISCC.exe (Inno Setup 6)."
}

Write-Host "[4/4] Compilando instalador con asistente (Wizard)..." -ForegroundColor Cyan
& $iscc "packaging\TicketHub.iss"
if ($LASTEXITCODE -ne 0) { throw "Fallo ISCC.exe" }

Write-Host "`nListo!" -ForegroundColor Green
Write-Host "  Ejecutable portable: $projectRoot\target\jpackage\TicketHub\TicketHub.exe"
Write-Host "  Instalador Wizard:   $projectRoot\target\installer\TicketHub-Setup-1.0.0.exe"
