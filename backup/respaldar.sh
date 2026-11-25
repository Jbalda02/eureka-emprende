#!/bin/sh
# Respaldo completo e inmediato de Conecta Emprende (RF-29, RNF-11, riesgo R9).
#
# Genera en el directorio de respaldos, con la fecha y hora en el nombre:
#   db_AAAAMMDD-HHMMSS.dump        base PostgreSQL (pg_dump -Fc, formato personalizado)
#   uploads_AAAAMMDD-HHMMSS.tar.gz archivos subidos (volumen uploads_data)
#   sha256_AAAAMMDD-HHMMSS.txt     sumas SHA-256 para verificar la integridad al restaurar
# y despues elimina los respaldos con mas de BACKUP_RETENTION_DAYS dias.
#
# Lo usa el ciclo automatico (ciclo-respaldo.sh) y sirve como respaldo manual:
#   docker compose exec backup sh /backup/respaldar.sh
#
# Variables (todas con valor por defecto):
#   PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE  conexion estandar de libpq
#   BACKUP_RETENTION_DAYS  dias que se conservan los respaldos (30)
#   RESPALDOS_DIR          directorio de respaldos dentro del contenedor (/backups)
#   UPLOADS_DIR            directorio de archivos dentro del contenedor (/data/uploads)

set -eu

DESTINO="${RESPALDOS_DIR:-/backups}"
ARCHIVOS="${UPLOADS_DIR:-/data/uploads}"
RETENCION="${BACKUP_RETENTION_DAYS:-30}"
BASE="${PGDATABASE:-eurekaEmprende}"

log() { echo "[respaldo $(date '+%Y-%m-%d %H:%M:%S %Z')] $*"; }
fallar() { log "ERROR: $*" >&2; exit 1; }

# Los respaldos contienen datos personales: solo su dueno puede leerlos.
umask 077

case "$RETENCION" in
    ''|*[!0-9]*) fallar "BACKUP_RETENTION_DAYS debe ser un numero entero de dias (valor actual: '$RETENCION')" ;;
esac
[ "$RETENCION" -ge 1 ] || fallar "BACKUP_RETENTION_DAYS debe ser al menos 1"
mkdir -p "$DESTINO" || fallar "no se pudo crear el directorio de respaldos $DESTINO"
[ -w "$DESTINO" ] || fallar "no se puede escribir en $DESTINO"
[ -d "$ARCHIVOS" ] || fallar "no existe el directorio de archivos $ARCHIVOS (falta montar el volumen uploads_data)"

ID="$(date +%Y%m%d-%H%M%S)"
DUMP="db_$ID.dump"
TAR="uploads_$ID.tar.gz"
SUMAS="sha256_$ID.txt"

# Todo se escribe primero con sufijo .parcial: solo un respaldo completo recibe su nombre final.
limpiar() { rm -f "$DESTINO/$DUMP.parcial" "$DESTINO/$TAR.parcial" "$DESTINO/$SUMAS.parcial"; }
trap limpiar EXIT
trap 'exit 1' INT TERM

inicio=$(date +%s)
log "Inicio del respaldo $ID (base '$BASE' en ${PGHOST:-localhost}:${PGPORT:-5432}, archivos en $ARCHIVOS)"

# 1. Base de datos
pg_dump --format=custom --dbname="$BASE" --file="$DESTINO/$DUMP.parcial" \
    || fallar "pg_dump termino con error; no se genero el respaldo $ID"
# Comprueba que el archivo generado sea un respaldo legible por pg_restore
pg_restore --list "$DESTINO/$DUMP.parcial" > /dev/null \
    || fallar "el respaldo de la base $DUMP no es legible por pg_restore"

# 2. Archivos subidos. GNU tar devuelve 1 si un archivo cambio mientras se leia
#    (alguien subio una imagen en ese momento): se acepta con un aviso.
estado=0
tar -czf "$DESTINO/$TAR.parcial" -C "$ARCHIVOS" . || estado=$?
if [ "$estado" -eq 1 ]; then
    log "AVISO: algun archivo cambio durante la copia; el respaldo de archivos se conserva igualmente"
elif [ "$estado" -ne 0 ]; then
    fallar "tar termino con codigo $estado; no se genero el respaldo $ID"
fi
gzip -t "$DESTINO/$TAR.parcial" || fallar "el archivo $TAR esta corrupto"

# 3. Nombres definitivos y sumas de verificacion
mv "$DESTINO/$DUMP.parcial" "$DESTINO/$DUMP"
mv "$DESTINO/$TAR.parcial" "$DESTINO/$TAR"
( cd "$DESTINO" && sha256sum "$DUMP" "$TAR" > "$SUMAS.parcial" && mv "$SUMAS.parcial" "$SUMAS" ) \
    || fallar "no se pudieron calcular las sumas SHA-256"

fin=$(date +%s)
num_archivos=$(tar -tzf "$DESTINO/$TAR" | grep -vc '/$' || true)
log "Respaldo $ID completado en $((fin - inicio)) s:"
log "  $DUMP ($(du -h "$DESTINO/$DUMP" | cut -f1))"
log "  $TAR ($(du -h "$DESTINO/$TAR" | cut -f1), $num_archivos archivos)"

# 4. Retencion: borra lo que tenga mas de RETENCION dias. Solo se ejecuta despues de un
#    respaldo exitoso, asi que siempre queda al menos el respaldo recien creado.
minutos=$((RETENCION * 1440))
find "$DESTINO" -maxdepth 1 -type f \
    \( -name 'db_*.dump' -o -name 'uploads_*.tar.gz' -o -name 'sha256_*.txt' -o -name '*.parcial' \) \
    -mmin +"$minutos" -print | while read -r viejo; do
        rm -f "$viejo" && log "Eliminado por retencion (> $RETENCION dias): $(basename "$viejo")"
    done

total=$(find "$DESTINO" -maxdepth 1 -type f -name 'db_*.dump' | wc -l)
log "Respaldos disponibles: $total (retencion de $RETENCION dias) en $DESTINO"
