-- RF-07 (T4.4): canal por el que llegó cada valoración: 'QR' (se escaneó el código del emprendimiento) o
-- 'ENLACE' (ficha pública). Columna nueva que admite nulos y sin valor por defecto: las valoraciones y
-- autoevaluaciones existentes quedan en NULL (canal desconocido). Las autoevaluaciones nuevas también
-- quedan en NULL: no son valoraciones de un visitante.
-- Solo aditivo e idempotente: la restricción se crea junto con la columna, solo si la columna no existía.

ALTER TABLE public.respuesta
    ADD COLUMN IF NOT EXISTS canal_origen character varying(20)
        CONSTRAINT respuesta_canal_origen_check CHECK (canal_origen IN ('QR', 'ENLACE'));

COMMENT ON COLUMN public.respuesta.canal_origen IS
    'Canal de la valoración: QR o ENLACE. NULL en las anteriores al Sprint 4 y en las autoevaluaciones.';
