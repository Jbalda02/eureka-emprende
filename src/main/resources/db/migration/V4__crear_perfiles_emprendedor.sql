-- RF-02 / RF-03: atributos propios del emprendedor (no de un usuario genérico) que alimentan la
-- personalización de la IA: sector, etapa, antigüedad, tamaño de equipo, ubicación operativa y
-- objetivo a corto plazo. Una fila por usuario EMPRENDEDOR, creada la primera vez que guarda su perfil.
-- Tabla nueva: no modifica datos existentes.
-- - La antigüedad se guarda como fecha de inicio de actividades y se calcula al leer.
-- - La ubicación operativa reutiliza el catálogo existente de ciudades (y su provincia).
-- - No se reutiliza informacion_representante: es por emprendimiento (un usuario puede tener varios)
--   y su "integrantes_equipo" es texto libre con nombres, no un tamaño.

CREATE TABLE IF NOT EXISTS public.perfiles_emprendedor (
    id                       bigint GENERATED ALWAYS AS IDENTITY,
    id_usuario               bigint                   NOT NULL,
    id_sector                bigint,
    id_etapa                 bigint,
    id_objetivo              bigint,
    fecha_inicio_actividades date,
    tamano_equipo            integer,
    id_ciudad                bigint,
    fecha_actualizacion      timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT perfiles_emprendedor_pkey PRIMARY KEY (id),
    CONSTRAINT perfiles_emprendedor_usuario_key UNIQUE (id_usuario),
    CONSTRAINT perfiles_emprendedor_usuario_fkey
        FOREIGN KEY (id_usuario) REFERENCES public.usuarios (id_usuario) ON DELETE CASCADE,
    CONSTRAINT perfiles_emprendedor_sector_fkey
        FOREIGN KEY (id_sector) REFERENCES public.sectores_emprendimiento (id),
    CONSTRAINT perfiles_emprendedor_etapa_fkey
        FOREIGN KEY (id_etapa) REFERENCES public.etapas_emprendimiento (id),
    CONSTRAINT perfiles_emprendedor_objetivo_fkey
        FOREIGN KEY (id_objetivo) REFERENCES public.objetivos_emprendimiento (id),
    CONSTRAINT perfiles_emprendedor_ciudad_fkey
        FOREIGN KEY (id_ciudad) REFERENCES public.ciudades (id),
    CONSTRAINT perfiles_emprendedor_tamano_equipo_check CHECK (tamano_equipo IS NULL OR tamano_equipo >= 1)
);

CREATE INDEX IF NOT EXISTS idx_perfiles_emprendedor_sector ON public.perfiles_emprendedor (id_sector);
CREATE INDEX IF NOT EXISTS idx_perfiles_emprendedor_etapa ON public.perfiles_emprendedor (id_etapa);
CREATE INDEX IF NOT EXISTS idx_perfiles_emprendedor_objetivo ON public.perfiles_emprendedor (id_objetivo);

COMMENT ON TABLE public.perfiles_emprendedor IS
    'Atributos del perfil de emprendedor (RF-02). Uno por usuario.';
COMMENT ON COLUMN public.perfiles_emprendedor.fecha_inicio_actividades IS
    'Inicio de actividades del emprendimiento; la antigüedad se calcula a partir de esta fecha.';
COMMENT ON COLUMN public.perfiles_emprendedor.tamano_equipo IS
    'Personas en el equipo, incluido el emprendedor. El máximo (1000, provisional) lo valida la aplicación.';
COMMENT ON COLUMN public.perfiles_emprendedor.id_ciudad IS
    'Ubicación operativa: ciudad del catálogo existente.';
