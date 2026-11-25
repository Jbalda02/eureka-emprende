#!/bin/sh
# Ciclo de respaldo automatico de Conecta Emprende (RF-29, RNF-11).
# Es el proceso principal del servicio `backup` del compose:
#   - al arrancar, si no hay un respaldo de las ultimas 24 h, hace uno de inmediato (RPO <= 24 h
#     aunque el servidor haya estado apagado a la hora programada);
#   - despues hace un respaldo completo cada dia a la hora BACKUP_TIME (zona horaria TZ);
#   - si un respaldo falla, lo reintenta hasta 3 veces, con 15 minutos de espera entre intentos.
#
# Variables: BACKUP_TIME (HH:MM, por defecto 03:00), TZ, y las de respaldar.sh.

set -eu

HORA="${BACKUP_TIME:-03:00}"
DESTINO="${RESPALDOS_DIR:-/backups}"
SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
REINTENTOS=3
ESPERA_REINTENTO=900

log() { echo "[ciclo $(date '+%Y-%m-%d %H:%M:%S %Z')] $*"; }

case "$HORA" in
    [01][0-9]:[0-5][0-9]|2[0-3]:[0-5][0-9]) ;;
    *) log "ERROR: BACKUP_TIME debe tener el formato HH:MM de 24 horas (valor actual: '$HORA')" >&2; exit 1 ;;
esac

# docker compose stop envia SIGTERM: se termina enseguida en lugar de esperar 10 s al SIGKILL.
trap 'log "Senal de parada recibida; fin del ciclo de respaldos"; exit 0' INT TERM

# Duerme hasta el instante (epoch) indicado. Duerme en tramos de 5 minutos y vuelve a mirar
# el reloj, asi la hora se respeta aunque el equipo se suspenda (por ejemplo Docker Desktop).
dormir_hasta() {
    while :; do
        ahora=$(date +%s)
        [ "$ahora" -lt "$1" ] || return 0
        tramo=$(($1 - ahora))
        [ "$tramo" -le 300 ] || tramo=300
        sleep "$tramo" &
        wait $! || true
    done
}

# Epoch de la proxima ocurrencia de HORA (hoy si aun no paso, si no manana).
proxima_ejecucion() {
    h=${HORA%%:*}; m=${HORA##*:}
    ah=$(date +%H); am=$(date +%M); as=$(date +%S)
    # Quita el cero a la izquierda: "08" no es un numero valido en la aritmetica de sh.
    h=${h#0}; m=${m#0}; ah=${ah#0}; am=${am#0}; as=${as#0}
    faltan=$(( (h * 3600 + m * 60) - (ah * 3600 + am * 60 + as) ))
    [ "$faltan" -gt 0 ] || faltan=$((faltan + 86400))
    echo $(( $(date +%s) + faltan ))
}

esperar_postgres() {
    until pg_isready --quiet --timeout=5; do
        log "Esperando a PostgreSQL en ${PGHOST:-localhost}:${PGPORT:-5432}..."
        sleep 5 &
        wait $! || true
    done
}

respaldar_con_reintentos() {
    intento=1
    while :; do
        esperar_postgres
        if sh "$SCRIPTS/respaldar.sh"; then
            return 0
        fi
        if [ "$intento" -ge "$REINTENTOS" ]; then
            log "ERROR: el respaldo fallo $REINTENTOS veces seguidas; se intentara de nuevo a las $HORA"
            return 1
        fi
        log "El respaldo fallo (intento $intento de $REINTENTOS); se reintenta en $((ESPERA_REINTENTO / 60)) minutos"
        intento=$((intento + 1))
        dormir_hasta $(( $(date +%s) + ESPERA_REINTENTO ))
    done
}

log "Servicio de respaldos iniciado: respaldo diario a las $HORA ($(date +%Z)), retencion de ${BACKUP_RETENTION_DAYS:-30} dias, destino $DESTINO"
mkdir -p "$DESTINO"

if find "$DESTINO" -maxdepth 1 -type f -name 'db_*.dump' -mmin -1440 | grep -q .; then
    log "Ya existe un respaldo de las ultimas 24 h; se espera a la hora programada"
else
    log "No hay respaldos de las ultimas 24 h: se hace uno ahora"
    respaldar_con_reintentos || true
fi

while :; do
    objetivo=$(proxima_ejecucion)
    log "Proximo respaldo: $(date -d "@$objetivo" '+%Y-%m-%d %H:%M %Z' 2>/dev/null || echo "a las $HORA")"
    dormir_hasta "$objetivo"
    respaldar_con_reintentos || true
done
