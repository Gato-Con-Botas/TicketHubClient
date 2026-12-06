$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ClientDir = Split-Path -Parent $ScriptDir
$ApiDir = Join-Path (Split-Path -Parent $ClientDir) "TicketHub-API"

if (-not (Test-Path $ApiDir)) {
    Write-Error "No se encontró el repositorio TicketHub-API en: $ApiDir"
    exit 1
}

Write-Host "1. Verificando Docker Desktop..." -ForegroundColor Cyan
docker info --format "{{.ServerVersion}}" | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Error "Docker Desktop no está ejecutándose. Abre Docker Desktop, espera a que inicie y vuelve a ejecutar este script."
    exit 1
}

$EnvFile = Join-Path $ApiDir ".env"
if (-not (Test-Path $EnvFile)) {
    Write-Host "Creando .env en TicketHub-API..." -ForegroundColor Cyan
    $envContent = Get-Content (Join-Path $ApiDir ".env.example") -Raw
    $envContent = $envContent -replace 'ADMIN_PASSWORD=.*', 'ADMIN_PASSWORD=Admin1234!'
    $envContent = $envContent -replace 'PAYMENT_NAMESPACE=.*', 'PAYMENT_NAMESPACE=tickethub-local'
    $envContent = $envContent -replace 'STRIPE_SECRET_KEY=.*', 'STRIPE_SECRET_KEY=sk_test_local_mock'
    $envContent = $envContent -replace 'STRIPE_API_BASE=.*', 'STRIPE_API_BASE=http://stripe-mock:4242'
    Set-Content -Path $EnvFile -Value $envContent -Encoding UTF8
}

$envText = Get-Content $EnvFile -Raw
$useStripeMock = $envText -match 'STRIPE_API_BASE=.*stripe-mock'

Write-Host "2. Levantando contenedores de TicketHub-API..." -ForegroundColor Cyan
Push-Location $ApiDir
try {
    if ($useStripeMock) {
        docker compose -f docker-compose.yml -f (Join-Path $ScriptDir "docker-compose.stripe-mock.yml") up -d --build
    } else {
        docker compose up -d --build --remove-orphans
    }
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "3. Esperando a que el API Gateway responda en http://localhost:8080/api/v1/health..." -ForegroundColor Cyan
    $ready = $false
    for ($i = 0; $i -lt 45; $i++) {
        try {
            $health = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/health" -TimeoutSec 3
            if ($health.services.identity -eq "UP" -and
                $health.services.catalog -eq "UP" -and
                $health.services.inventory -eq "UP" -and
                $health.services.purchase -eq "UP") {
                $ready = $true
                break
            }
        } catch {
            Start-Sleep -Seconds 2
        }
        Start-Sleep -Seconds 2
    }
    if (-not $ready) {
        Write-Error "El API Gateway o alguno de sus servicios no alcanzó el estado UP a tiempo."
        exit 1
    }

    Write-Host "4. Creando usuario Administrador inicial..." -ForegroundColor Cyan
    docker compose exec -T identity-service npm run create-admin
} finally {
    Pop-Location
}

Write-Host "5. Precargando usuarios, recintos y eventos de prueba..." -ForegroundColor Cyan
Push-Location $ClientDir
try {
    node (Join-Path $ScriptDir "seed-data.mjs")
} finally {
    Pop-Location
}

Write-Host "`n¡Todo listo! Ya puedes iniciar TicketHubClient desde IntelliJ o con .\mvnw.cmd javafx:run" -ForegroundColor Green
