# Migraciones de base de datos (RNF-10)

Todo cambio de esquema posterior a la base heredada de la versión 1 se hace con **scripts Flyway
versionados**. Flyway corre automáticamente al arrancar el backend, antes de que JPA se inicialice
(`spring.jpa.hibernate.ddl-auto` sigue en `none`: Hibernate nunca modifica el esquema).

## Cómo funciona la línea base

- El esquema de la versión 1 viene del respaldo heredado `dump-copy-1-eurekaEmprende-202602170822.sql`
  (en la raíz del repositorio padre), que `initdb/01-restaurar-bd.sh` restaura la primera vez que se
  crea el contenedor de PostgreSQL.
- Ese respaldo es la **línea base (versión 0)**. Con `spring.flyway.baseline-on-migrate=true` y
  `spring.flyway.baseline-version=0`, la primera vez que el backend arranca contra una base que ya
  tiene tablas pero no tiene historial de Flyway, Flyway crea la tabla `flyway_schema_history`,
  registra la línea base 0 y aplica encima todos los scripts `V1`, `V2`, ...
- Así funciona igual en una base local que ya existía y en una instalación nueva restaurada desde el
  respaldo. En los arranques siguientes solo se aplican los scripts que falten.

## Dónde van los scripts

```
src/main/resources/db/migration/
```

## Cómo nombrarlos

```
V<número>__<descripcion_en_snake_case>.sql
```

- `V` mayúscula, número entero consecutivo y **dos** guiones bajos antes de la descripción.
- La descripción en español, en minúsculas y con guiones bajos: dice qué hace el script.
- Ejemplos: `V1__crear_tokens_restablecimiento_contrasena.sql`,
  `V2__agregar_foto_perfil_usuarios.sql`.
- Antes de crear el tuyo, revisa el último número usado en la carpeta y usa el siguiente. Si dos
  ramas usan el mismo número, quien integre después debe renumerar el suyo antes de fusionar.

## Cómo escribirlos

- Un script por cambio lógico (una tabla nueva, una columna nueva, un índice...).
- Incrementales: solo describen el cambio, nunca recrean el esquema completo.
- Idempotentes cuando sea posible: `CREATE TABLE IF NOT EXISTS`, `ADD COLUMN IF NOT EXISTS`,
  `CREATE INDEX IF NOT EXISTS`, `DROP ... IF EXISTS`.
- Califica las tablas con el esquema (`public.usuarios`).
- Los nombres de tablas y columnas siguen el estilo de la base heredada: español, `snake_case`,
  claves primarias `id` o `id_<entidad>` de tipo `bigint GENERATED ALWAYS AS IDENTITY` y claves
  foráneas `bigint` que referencian a `id_<entidad>`.
- Fechas nuevas como `timestamp with time zone`.
- Agrega un comentario al inicio con el requerimiento (RF/RNF) que motiva el cambio.
- Si la entidad JPA cambia, actualízala en el mismo cambio que el script.
- Datos de catálogo o correcciones de datos también van en scripts versionados, no a mano.

## Prohibido

1. **Editar el respaldo heredado** `dump-copy-1-eurekaEmprende-202602170822.sql`: es la línea base
   del proyecto (RNF-10 exige cero modificaciones directas sobre él).
2. **Editar, renombrar o borrar un script ya aplicado** en cualquier base (local, pruebas o
   servidor UEES). Flyway guarda su checksum: si cambia, el backend no arranca
   (`Validate failed: Migration checksum mismatch`). Para corregir un script ya aplicado se crea uno
   nuevo con el número siguiente.
3. Cambiar el esquema a mano con `psql`, DBeaver o cualquier otra herramienta, o activar
   `ddl-auto=update`.
4. Usar `flyway clean` (borra toda la base). Está deshabilitado por defecto.

## Cómo probar un script nuevo

1. Saca un respaldo de tu base local:
   ```bash
   docker exec eureka-emprende-postgres-1 pg_dump -U postgres -d eurekaEmprende -Fc > respaldo.pgdump
   ```
2. Levanta el backend (`docker compose up -d --build backend`) y revisa en el log las líneas de
   Flyway (`Migrating schema "public" to version ...` y `Successfully applied ...`).
3. Comprueba el historial:
   ```bash
   docker exec eureka-emprende-postgres-1 psql -U postgres -d eurekaEmprende \
     -c "SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank;"
   ```
4. Para probarlo también sobre una instalación nueva, recrea la base desde el respaldo heredado
   (borra el volumen `postgres_data` **solo** después de sacar tu respaldo) y vuelve a arrancar.

## Si una migración falla

En PostgreSQL cada script corre dentro de una transacción: si falla, se revierte completo, no queda
registrado en `flyway_schema_history` y el backend no arranca. Como no llegó a aplicarse, en este
caso sí se puede corregir el mismo script y volver a arrancar. Evita en los scripts sentencias que
no admiten transacción (por ejemplo `CREATE INDEX CONCURRENTLY`); si alguna vez quedara una fila con
`success = false`, restaura el respaldo y elimina esa fila antes de reintentar.

## Historial

| Versión | Script | Requerimiento |
|---|---|---|
| 0 | Línea base: respaldo heredado de la versión 1 | RNF-10 |
| 1 | `V1__crear_tokens_restablecimiento_contrasena.sql` | RF-36, RNF-08 |
| 2 | `V2__agregar_foto_perfil_usuarios.sql` (3 columnas nulas en `usuarios`) | RF-01 |
| 3 | `V3__crear_catalogos_perfil_emprendedor.sql` (sectores, etapas y objetivos, con valores iniciales) | RF-02 |
| 4 | `V4__crear_perfiles_emprendedor.sql` | RF-02, RF-03 |
| 5 | `V5__crear_consentimientos_ia.sql` (historial de solo inserción) | RF-38, RNF-16 |
| 6 | `V6__crear_emprendimiento_qr.sql` (tabla nueva y un QR por emprendimiento PUBLICADO) | RF-06, RF-07 |
| 7 | `V7__agregar_canal_origen_respuesta.sql` (columna nula `respuesta.canal_origen`: QR o ENLACE) | RF-07 |
| 8 | `V8__crear_parametros_sistema.sql` (tabla nueva y umbral inicial 2.0) | RF-10, RF-11b |

Las versiones 2 a 8 son solo aditivas (tablas nuevas y columnas que admiten nulos; no modifican ni
borran datos existentes).
