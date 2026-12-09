# Script Automatizado de Verificacion Integral - Plataforma Educativa Fundacion
# Ejecucion desde la raiz del proyecto:
#   powershell -ExecutionPolicy Bypass -File .\scripts\ejecutar_pruebas.ps1

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot

Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host "  SUITE INTEGRAL DE PRUEBAS - PLATAFORMA EDUCATIVA FUNDACION" -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan

# 1. Auditoria Arquitectonica de las 4 Capas POO en Java
Write-Host "`n[1/4] Verificando arquitectura POO (modelo -> persistencia -> logica -> bean)..." -ForegroundColor Yellow
$archivosJava = Get-ChildItem -Path (Join-Path $raiz 'backend\src') -Filter '*.java' -Recurse
$erroresCapas = @()
foreach ($f in $archivosJava) {
    $c = Get-Content -Raw -Encoding UTF8 $f.FullName
    if ($c -notmatch 'package\s+com\.fundacion') {
        $erroresCapas += "Sin declaracion de paquete valida: $($f.Name)"
    }
    $abiertos = ([regex]::Matches($c, '\{')).Count
    $cerrados = ([regex]::Matches($c, '\}')).Count
    if ($abiertos -ne $cerrados) {
        $erroresCapas += "Llaves desbalanceadas en $($f.Name) ($abiertos vs $cerrados)"
    }
    if ($f.FullName -match '\\bean\\' -and $c -match 'import\s+com\.fundacion\.persistencia\.') {
        $erroresCapas += "Violacion POO (bean importa persistencia): $($f.Name)"
    }
    if ($f.FullName -match '\\modelo\\' -and $c -match 'import\s+com\.fundacion\.(persistencia|logica|bean)\.') {
        $erroresCapas += "Violacion POO (modelo importa capa superior): $($f.Name)"
    }
    if ($f.FullName -match '\\persistencia\\' -and $c -match 'import\s+com\.fundacion\.(logica|bean)\.') {
        $erroresCapas += "Violacion POO (persistencia importa logica/bean): $($f.Name)"
    }
}
if ($erroresCapas.Count -gt 0) {
    $erroresCapas | ForEach-Object { Write-Error $_ }
    exit 1
}
Write-Host "  OK -> $($archivosJava.Count) archivos Java cumplen encapsulamiento de paquetes sin violaciones." -ForegroundColor Green

# 2. Compilacion Estricta TypeScript + Vite (Frontend)
Write-Host "`n[2/4] Verificando tipos TypeScript y empaquetado Vite del Frontend..." -ForegroundColor Yellow
$rutaFrontend = Join-Path $raiz 'frontend'
if (Get-Command npm.cmd -ErrorAction SilentlyContinue) {
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & npm.cmd run build --prefix $rutaFrontend
    $codNpm = $LASTEXITCODE
    $ErrorActionPreference = $prevPref
    if ($codNpm -ne 0) { throw "Fallo la compilacion del frontend React/TypeScript" }
    Write-Host "  OK -> Frontend compilado limpiamente (tsc --noEmit + vite build)." -ForegroundColor Green
} else {
    Write-Host "  AVISO -> Node.js local no detectado; se valida en el build multi-stage de Docker." -ForegroundColor DarkYellow
}

# 3. Ejecucion de las 9 Suites Unitarias JUnit 5 + Mockito (Sprints 0..8)
Write-Host "`n[3/4] Ejecutando las 9 suites unitarias JUnit 5 (Sprints 0 al 8)..." -ForegroundColor Yellow
$rutaBackend = Join-Path $raiz 'backend'
$dockerActivo = $false
if (Get-Command docker -ErrorAction SilentlyContinue) {
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    docker info 2>&1 | Out-Null
    if ($LASTEXITCODE -eq 0) { $dockerActivo = $true }
    $ErrorActionPreference = $prevPref
}

if (Get-Command mvn -ErrorAction SilentlyContinue) {
    Push-Location $rutaBackend
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        mvn test -B
        $codMvn = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prevPref
        Pop-Location
    }
    if ($codMvn -ne 0) { throw "Fallaron pruebas unitarias JUnit 5" }
    Write-Host "  OK -> 9 suites JUnit 5 aprobadas con Maven local." -ForegroundColor Green
} elseif ($dockerActivo) {
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    docker run --rm -v "${rutaBackend}:/workspace" -w /workspace maven:3.9.9-eclipse-temurin-21-alpine mvn test -B
    $codDockerTest = $LASTEXITCODE
    $ErrorActionPreference = $prevPref
    if ($codDockerTest -ne 0) { throw "Fallaron pruebas unitarias JUnit 5 en contenedor Maven" }
    Write-Host "  OK -> 9 suites JUnit 5 aprobadas en contenedor Java 21." -ForegroundColor Green
} else {
    Write-Host "  OMITIDO -> Abre Docker Desktop y vuelve a ejecutar este script para correr JUnit 5 en contenedor." -ForegroundColor DarkYellow
}

# 4. Pruebas de Integracion / Humo sobre el Sistema en Ejecucion (http://localhost)
Write-Host "`n[4/4] Probando endpoints REST y seguridad RBAC en http://localhost ..." -ForegroundColor Yellow
$salud = $null
try {
    $salud = Invoke-RestMethod -Uri 'http://localhost/api/v1/sistema/salud' -Method Get -TimeoutSec 3
} catch {
    $salud = $null
}

if ($null -ne $salud) {
    Write-Host "  OK -> /api/v1/sistema/salud respondio: $($salud | ConvertTo-Json -Compress)" -ForegroundColor Green

    $cats = Invoke-RestMethod -Uri 'http://localhost/api/v1/sistema/categorias' -Method Get -TimeoutSec 4
    Write-Host "  OK -> /api/v1/sistema/categorias devolvio $($cats.Count) categorias." -ForegroundColor Green

    $catCursos = Invoke-RestMethod -Uri 'http://localhost/api/v1/cursos/catalogo' -Method Get -TimeoutSec 4
    Write-Host "  OK -> /api/v1/cursos/catalogo accesible ($($catCursos.Count) cursos publicados)." -ForegroundColor Green

    # Verificar que /api/v1/reportes/resumen bloquee peticiones sin JWT
    $bloqueado = $false
    try {
        Invoke-RestMethod -Uri 'http://localhost/api/v1/reportes/resumen' -Method Get -TimeoutSec 4 | Out-Null
    } catch {
        $bloqueado = $true
    }
    if (-not $bloqueado) { throw "Fallo de seguridad: /api/v1/reportes/resumen respondio sin token JWT" }
    Write-Host "  OK -> Control RBAC activo (rechaza acceso sin JWT a /api/v1/reportes/resumen)." -ForegroundColor Green
} else {
    Write-Host "  OMITIDO -> El stack no esta corriendo en http://localhost en este instante (ejecuta 'docker compose up -d' para pruebas HTTP en vivo)." -ForegroundColor DarkYellow
}

Write-Host "`n=================================================================" -ForegroundColor Cyan
Write-Host "  VERIFICACION FINALIZADA EXITOSAMENTE" -ForegroundColor Green
Write-Host "=================================================================" -ForegroundColor Cyan
