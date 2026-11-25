-- RF-01: fotografía de perfil del usuario (foto procesada y miniatura).
-- Se guardan las CLAVES de los archivos en el almacenamiento local (FileStorageService), no URLs:
-- las fotos son datos personales y se sirven solo por URL firmada de 15 minutos (RNF-18).
-- Cambio solo aditivo: columnas nuevas que admiten nulos. Los usuarios existentes quedan sin foto.

ALTER TABLE public.usuarios ADD COLUMN IF NOT EXISTS foto_perfil character varying(255);
ALTER TABLE public.usuarios ADD COLUMN IF NOT EXISTS foto_miniatura character varying(255);
ALTER TABLE public.usuarios ADD COLUMN IF NOT EXISTS fecha_actualizacion_foto timestamp with time zone;

COMMENT ON COLUMN public.usuarios.foto_perfil IS
    'Clave en el almacenamiento de la foto de perfil (máximo 800 px, sin metadatos). NULL si no tiene foto (RF-01).';
COMMENT ON COLUMN public.usuarios.foto_miniatura IS
    'Clave en el almacenamiento de la miniatura de 128 x 128 px de la foto de perfil (RF-01).';
COMMENT ON COLUMN public.usuarios.fecha_actualizacion_foto IS
    'Momento en que se cargó la foto de perfil actual.';
