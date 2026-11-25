#!/bin/sh
# Restauracion de un respaldo de Conecta Emprende (RNF-11): base de datos y/o archivos.
#
# Uso (dentro del servicio backup):
#   docker compose exec backup sh /backup/restaurar.sh --listar
#   docker compose exec backup sh /backup/restaurar.sh [opciones] <ID|ultimo>
#
#   ID        identificador del respaldo, AAAAMMDD-HHMMSS (por ejemplo 20261124-030000)
#   ultimo    el respaldo mas reciente
#
# Opciones:
#   --solo-base               restaura solo la base de datos
#   --solo-archivos           restaura solo los archivos subidos
#   --base-destino NOMBRE     base donde se restaura (por defecto PGDATABASE, la base en uso).
#                             Para simulacros usa otra, p. ej. eurekaEmprende_restore_test
#   --archivos-destino DIR    directorio donde se extraen los archivos (por defecto UPLOADS_DIR,
#                             el volumen en uso). Para simulacros usa otro, p. ej. /tmp/prueba
#   --sin-respaldo-previo     no hace el respaldo de seguridad previo (ver abajo)
#   --si                      no pide confirmacion (obligatorio si no hay terminal interactiva)
#
# Garantias:
#   - Nada se toca sin confirmacion: hay que escribir RESTAURAR o pasar --si.
#   - Se verifican las sumas SHA-256 del respaldo antes de empezar.
#   - La base se restaura primero en una base temporal; solo si pg_restore termina sin errores
#     se intercambia por la de destino. La base reemplazada no se borra: queda renombrada como
#     <destino>_previo_<fecha> para poder volver atras.
#   - Si se restaura sobre los datos en uso, antes se hace un respaldo de seguridad completo.
#   - Los archivos se extraen sobre el directorio de destino sin borrar los existentes (los
#     nombres son UUID, asi que no hay choques; los archivos sobrantes no estan referenciados).

set -eu

DESTINO="${RESPALDOS_DIR:-/backups}"
BASE_EN_USO="${PGDATABASE:-eurekaEmprende}"
ARCHIVOS_EN_USO="${UPLOADS_DIR:-/data/uploads}"
SCRIPTS="$(cd "$(dirname "$0")" && pwd)"

log() { echo "[restaurar $(date '+%Y-%m-%d %H:%M:%S %Z')] $*"; }
fallar() { log "ERROR: $*" >&2; exit 1; }
uso() { sed -n '2,29p' "$0" | sed 's/^# \{0,1\}//'; exit "${1:-0}"; }

listar() {
    echo "Respaldos en $DESTINO (ID, base, archivos):"
    encontrados=0
    for f in $(find "$DESTINO" -maxdepth 1 -type f \( -name 'db_*.dump' -o -name 'uploads_*.tar.gz' \) \
                | sed -E 's/.*_([0-9]{8}-[0-9]{6})\..*/\1/' | sort -u); do
        db="-"; up="-"
        [ -f "$DESTINO/db_$f.dump" ] && db=$(du -h "$DESTINO/db_$f.dump" | cut -f1)
        [ -f "$DESTINO/uploads_$f.tar.gz" ] && up=$(du -h "$DESTINO/uploads_$f.tar.gz" | cut -f1)
        printf '  %s   base: %-6s archivos: %s\n' "$f" "$db" "$up"
        encontrados=$((encontrados + 1))
    done
    [ "$encontrados" -gt 0 ] || echo "  (no hay respaldos)"
}

# Ejecuta SQL leido de la entrada estandar contra la base "postgres"; los nombres se pasan
# como variables de psql (:"var" los cita como identificadores, :'var' como literales).
sql() {
    PGOPTIONS='-c client_min_messages=warning' \
        psql --no-psqlrc --quiet --tuples-only --no-align -v ON_ERROR_STOP=1 --dbname=postgres "$@"
}

existe_base() {
    [ "$(sql -v nombre="$1" <<'SQL'
SELECT count(*) FROM pg_database WHERE datname = :'nombre';
SQL
)" = "1" ]
}

# --- Argumentos ----------------------------------------------------------------------------
RESTAURAR_BASE=1
RESTAURAR_ARCHIVOS=1
BASE_DESTINO="$BASE_EN_USO"
ARCHIVOS_DESTINO="$ARCHIVOS_EN_USO"
RESPALDO_PREVIO=1
CONFIRMADO=0
ID=""

while [ $# -gt 0 ]; do
    case "$1" in
        --listar) listar; exit 0 ;;
        --solo-base) RESTAURAR_ARCHIVOS=0 ;;
        --solo-archivos) RESTAURAR_BASE=0 ;;
        --base-destino) [ $# -ge 2 ] || fallar "--base-destino necesita un nombre"; BASE_DESTINO="$2"; shift ;;
        --archivos-destino) [ $# -ge 2 ] || fallar "--archivos-destino necesita un directorio"; ARCHIVOS_DESTINO="$2"; shift ;;
        --sin-respaldo-previo) RESPALDO_PREVIO=0 ;;
        --si) CONFIRMADO=1 ;;
        -h|--help|--ayuda) uso 0 ;;
        -*) echo "Opcion desconocida: $1" >&2; uso 2 ;;
        *) [ -z "$ID" ] || fallar "solo se puede indicar un respaldo"; ID="$1" ;;
    esac
    shift
done

[ -n "$ID" ] || uso 2
[ "$RESTAURAR_BASE" -eq 1 ] || [ "$RESTAURAR_ARCHIVOS" -eq 1 ] || fallar "--solo-base y --solo-archivos son excluyentes"

if [ "$ID" = "ultimo" ]; then
    if [ "$RESTAURAR_BASE" -eq 1 ]; then patron='db_*.dump'; else patron='uploads_*.tar.gz'; fi
    ID=$(find "$DESTINO" -maxdepth 1 -type f -name "$patron" | sed -E 's/.*_([0-9]{8}-[0-9]{6})\..*/\1/' | sort | tail -n 1)
    [ -n "$ID" ] || fallar "no hay respaldos en $DESTINO"
fi
case "$ID" in
    [0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]-[0-9][0-9][0-9][0-9][0-9][0-9]) ;;
    *) fallar "ID de respaldo invalido: '$ID' (formato AAAAMMDD-HHMMSS; usa --listar)" ;;
esac

DUMP="db_$ID.dump"
TAR="uploads_$ID.tar.gz"
SUMAS="sha256_$ID.txt"

if [ "$RESTAURAR_BASE" -eq 1 ]; then
    [ -f "$DESTINO/$DUMP" ] || fallar "no existe $DESTINO/$DUMP"
    case "$BASE_DESTINO" in
        ''|*[!A-Za-z0-9_]*) fallar "nombre de base no permitido: '$BASE_DESTINO' (solo letras, numeros y _)" ;;
        postgres|template0|template1) fallar "no se puede restaurar sobre la base del sistema '$BASE_DESTINO'" ;;
    esac
    [ "${#BASE_DESTINO}" -le 40 ] || fallar "el nombre de la base destino debe tener como maximo 40 caracteres"
fi
if [ "$RESTAURAR_ARCHIVOS" -eq 1 ]; then
    [ -f "$DESTINO/$TAR" ] || fallar "no existe $DESTINO/$TAR"
fi

# Se considera "en uso" lo que comparte nombre con la base o el directorio de la aplicacion.
TOCA_DATOS_EN_USO=0
[ "$RESTAURAR_BASE" -eq 1 ] && [ "$BASE_DESTINO" = "$BASE_EN_USO" ] && TOCA_DATOS_EN_USO=1
[ "$RESTAURAR_ARCHIVOS" -eq 1 ] && [ "$ARCHIVOS_DESTINO" = "$ARCHIVOS_EN_USO" ] && TOCA_DATOS_EN_USO=1

# --- Verificacion de integridad -----------------------------------------------------------
if [ -f "$DESTINO/$SUMAS" ]; then
    verificar=""
    [ "$RESTAURAR_BASE" -eq 1 ] && verificar="$DUMP"
    [ "$RESTAURAR_ARCHIVOS" -eq 1 ] && verificar="$verificar $TAR"
    for archivo in $verificar; do
        ( cd "$DESTINO" && grep " $archivo\$" "$SUMAS" | sha256sum -c --status ) \
            || fallar "la suma SHA-256 de $archivo no coincide: el respaldo esta danado"
    done
    log "Sumas SHA-256 verificadas"
else
    log "AVISO: no existe $SUMAS; se restaura sin verificar la integridad"
fi

# --- Confirmacion -------------------------------------------------------------------------
echo "Se va a restaurar el respaldo $ID:"
[ "$RESTAURAR_BASE" -eq 1 ] && echo "  - base de datos  $DUMP  ->  base '$BASE_DESTINO'"
[ "$RESTAURAR_ARCHIVOS" -eq 1 ] && echo "  - archivos       $TAR  ->  $ARCHIVOS_DESTINO"
if [ "$TOCA_DATOS_EN_USO" -eq 1 ]; then
    echo "  ATENCION: el destino son los datos EN USO por la aplicacion."
    echo "  Deten antes el backend:  docker compose stop backend"
    [ "$RESPALDO_PREVIO" -eq 1 ] && echo "  Antes de restaurar se hara un respaldo de seguridad de los datos actuales."
fi
if [ "$CONFIRMADO" -ne 1 ]; then
    [ -t 0 ] || fallar "sin terminal interactiva hay que confirmar con --si"
    printf 'Escribe RESTAURAR para continuar: '
    read -r respuesta || respuesta=""
    [ "$respuesta" = "RESTAURAR" ] || { log "Cancelado: no se modifico nada"; exit 1; }
fi

if [ "$TOCA_DATOS_EN_USO" -eq 1 ] && [ "$RESPALDO_PREVIO" -eq 1 ]; then
    log "Respaldo de seguridad previo a la restauracion..."
    sh "$SCRIPTS/respaldar.sh" || fallar "fallo el respaldo previo; no se restauro nada"
fi

inicio_total=$(date +%s)

# --- Base de datos ------------------------------------------------------------------------
if [ "$RESTAURAR_BASE" -eq 1 ]; then
    inicio=$(date +%s)
    TEMPORAL="${BASE_DESTINO}_restaurando"
    log "Creando la base temporal '$TEMPORAL'"
    sql -v tmp="$TEMPORAL" <<'SQL'
DROP DATABASE IF EXISTS :"tmp" WITH (FORCE);
CREATE DATABASE :"tmp";
SQL
    log "Restaurando $DUMP en '$TEMPORAL'..."
    if ! pg_restore --no-owner --no-privileges --exit-on-error --dbname="$TEMPORAL" "$DESTINO/$DUMP"; then
        sql -v tmp="$TEMPORAL" <<'SQL' || true
DROP DATABASE IF EXISTS :"tmp" WITH (FORCE);
SQL
        fallar "pg_restore fallo; la base '$BASE_DESTINO' no se modifico"
    fi

    PREVIO=""
    if existe_base "$BASE_DESTINO"; then
        PREVIO="${BASE_DESTINO}_previo_$(date +%Y%m%d%H%M%S)"
        log "Apartando la base actual '$BASE_DESTINO' como '$PREVIO'"
        # Corta las conexiones abiertas (p. ej. el backend) y renombra la base actual.
        if ! sql -v actual="$BASE_DESTINO" -v previo="$PREVIO" > /dev/null <<'SQL'
ALTER DATABASE :"actual" WITH ALLOW_CONNECTIONS false;
SELECT count(pg_terminate_backend(pid, 5000)) FROM pg_stat_activity WHERE datname = :'actual' AND pid <> pg_backend_pid();
ALTER DATABASE :"actual" RENAME TO :"previo";
ALTER DATABASE :"previo" WITH ALLOW_CONNECTIONS true;
SQL
        then
            sql -v actual="$BASE_DESTINO" <<'SQL' || true
ALTER DATABASE :"actual" WITH ALLOW_CONNECTIONS true;
SQL
            fallar "no se pudo apartar '$BASE_DESTINO' (deten el backend y reintenta). '$BASE_DESTINO' no se modifico; lo restaurado quedo en '$TEMPORAL'"
        fi
    fi
    if ! sql -v actual="$BASE_DESTINO" -v tmp="$TEMPORAL" <<'SQL'
ALTER DATABASE :"tmp" RENAME TO :"actual";
SQL
    then
        fallar "no se pudo renombrar '$TEMPORAL' a '$BASE_DESTINO'; la base anterior esta en '${PREVIO:-(no habia)}'"
    fi
    fin=$(date +%s)
    log "Base '$BASE_DESTINO' restaurada en $((fin - inicio)) s"
    [ -z "$PREVIO" ] || log "Cuando confirmes que todo funciona, borra la base anterior con: dropdb '$PREVIO'"
fi

# --- Archivos -----------------------------------------------------------------------------
if [ "$RESTAURAR_ARCHIVOS" -eq 1 ]; then
    inicio=$(date +%s)
    mkdir -p "$ARCHIVOS_DESTINO"
    log "Extrayendo $TAR en $ARCHIVOS_DESTINO..."
    tar -xzf "$DESTINO/$TAR" -C "$ARCHIVOS_DESTINO" || fallar "tar no pudo extraer $TAR"
    fin=$(date +%s)
    num=$(find "$ARCHIVOS_DESTINO" -type f | wc -l)
    log "Archivos restaurados en $((fin - inicio)) s ($num archivos en $ARCHIVOS_DESTINO)"
fi

log "Restauracion del respaldo $ID terminada en $(( $(date +%s) - inicio_total )) s"
if [ "$TOCA_DATOS_EN_USO" -eq 1 ]; then
    log "Vuelve a levantar el backend:  docker compose start backend"
fi
