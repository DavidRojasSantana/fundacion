#!/bin/sh
# ============================================================================
# Respaldo automatico diario de PostgreSQL con retencion de 14 dias (RQ26 / HU-T04)
# Funciona tanto dentro del contenedor postgres-backup como en cron de Ubuntu
# ============================================================================
set -eu

BACKUP_DIR="${BACKUP_DIR:-/backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
mkdir -p "$BACKUP_DIR"

while true; do
  FECHA=$(date +"%Y%m%d_%H%M%S")
  ARCHIVO="${BACKUP_DIR}/fundacion_db_${FECHA}.sql.gz"
  echo "[BACKUP] Generando respaldo comprimido en ${ARCHIVO}..."
  if pg_dump -h "${PGHOST:-postgres}" -U "${POSTGRES_USER}" -d "${POSTGRES_DB}" | gzip > "${ARCHIVO}"; then
    echo "[BACKUP] Respaldo exitoso (${ARCHIVO})"
    find "$BACKUP_DIR" -name "fundacion_db_*.sql.gz" -mtime +"$RETENTION_DAYS" -delete
  else
    echo "[BACKUP] Advertencia: fallo al ejecutar pg_dump"
  fi
  # Espera 24 horas (86400 segundos) hasta el siguiente respaldo diario
  sleep 86400
done
