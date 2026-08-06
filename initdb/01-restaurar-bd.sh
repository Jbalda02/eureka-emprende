#!/bin/bash
# Restaura el respaldo de la base de datos la primera vez que se crea el
# contenedor de PostgreSQL. La imagen oficial ejecuta automaticamente los
# archivos de /docker-entrypoint-initdb.d/ cuando el directorio de datos
# esta vacio.
#
# El respaldo esta en formato personalizado de pg_dump, por eso se usa
# pg_restore y no psql.

set -e

RESPALDO=/tmp/respaldo.pgdump

if [ ! -f "$RESPALDO" ]; then
    echo ">> ERROR: no se encontro el respaldo en $RESPALDO"
    echo ">> Verifica que dump-copy-1-eurekaEmprende-202602170822.sql este"
    echo ">> en la raiz del proyecto (un nivel arriba de eureka-emprende/)."
    exit 1
fi

echo ">> Restaurando la base de datos '$POSTGRES_DB' desde el respaldo..."

pg_restore \
    --username "$POSTGRES_USER" \
    --dbname "$POSTGRES_DB" \
    --no-owner \
    --no-privileges \
    "$RESPALDO"

echo ">> Restauracion completada."
