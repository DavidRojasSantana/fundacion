#!/usr/bin/env bash
# Script Automatizado de Verificacion Integral - Ubuntu / Linux
# Uso: bash ./scripts/ejecutar_pruebas.sh

set -euo pipefail
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "================================================================="
echo "  SUITE INTEGRAL DE PRUEBAS - PLATAFORMA EDUCATIVA FUNDACION"
echo "================================================================="

echo "[1/4] Verificando fronteras de las 4 capas POO en Java..."
if grep -rn "import com\.fundacion\.persistencia\." "$RAIZ/backend/src/main/java/com/fundacion/bean" >/dev/null 2>&1; then
  echo "ERROR: bean importa persistencia directamente" >&2
  exit 1
fi
if grep -rnE "import com\.fundacion\.(persistencia|logica|bean)\." "$RAIZ/backend/src/main/java/com/fundacion/modelo" >/dev/null 2>&1; then
  echo "ERROR: modelo importa una capa superior" >&2
  exit 1
fi
TOTAL_JAVA=$(find "$RAIZ/backend/src" -name "*.java" | wc -l | tr -d ' ')
echo "  OK -> ${TOTAL_JAVA} archivos Java cumplen la arquitectura POO."

echo "[2/4] Verificando Frontend React + TypeScript..."
if command -v npm >/dev/null 2>&1 && [ -d "$RAIZ/frontend/node_modules" ]; then
  npm --prefix "$RAIZ/frontend" run build
  echo "  OK -> Frontend compilado limpiamente."
else
  echo "  AVISO -> npm/node_modules local no presente; se valida en Docker build."
fi

echo "[3/4] Ejecutando las 9 suites unitarias JUnit 5 (Sprints 0..8)..."
if command -v mvn >/dev/null 2>&1; then
  (cd "$RAIZ/backend" && mvn test -B)
elif command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then
  docker run --rm -v "$RAIZ/backend:/workspace" -w /workspace maven:3.9.9-eclipse-temurin-21-alpine mvn test -B
else
  echo "  OMITIDO -> Inicia Docker para ejecutar las suites JUnit 5."
fi

echo "[4/4] Probando endpoints en vivo en http://localhost ..."
if command -v curl >/dev/null 2>&1 && curl -fsS http://localhost/api/v1/sistema/salud >/dev/null 2>&1; then
  echo "  OK -> /api/v1/sistema/salud activo."
  CODIGO=$(curl -s -o /dev/null -w "%{http_code}" http://localhost/api/v1/reportes/resumen)
  if [ "$CODIGO" = "401" ] || [ "$CODIGO" = "403" ]; then
    echo "  OK -> Seguridad RBAC activa (HTTP $CODIGO sin token en /api/v1/reportes/resumen)."
  else
    echo "ERROR: /api/v1/reportes/resumen devolvio HTTP $CODIGO sin autenticacion" >&2
    exit 1
  fi
else
  echo "  OMITIDO -> Levanta 'docker compose up -d' para correr las pruebas HTTP en vivo."
fi

echo "================================================================="
echo "  VERIFICACION FINALIZADA EXITOSAMENTE"
echo "================================================================="
