-- Sprint 5 (T5.4, T5.5; RF-12 a RF-17): roadmap estructurado en versiones, fases y tareas con estado y
-- avance. Solo aditivo e idempotente: tablas nuevas. La tabla heredada "roadmaps" (contenido JSON de la
-- v1) NO se toca: convive con estas y la aplicación la sigue leyendo como roadmap "HEREDADO".
--
-- Reversión (borra solo lo creado aquí):
--   DROP TABLE IF EXISTS public.roadmap_tareas, public.roadmap_fases, public.roadmap_versiones;

-- Cada generación o regeneración (RF-14) crea una versión; a lo sumo una vigente por emprendimiento
CREATE TABLE IF NOT EXISTS public.roadmap_versiones (
    id                     bigint GENERATED ALWAYS AS IDENTITY,
    id_emprendimiento      bigint                   NOT NULL,
    numero_version         integer                  NOT NULL,
    vigente                boolean                  NOT NULL DEFAULT true,
    origen                 character varying(20)    NOT NULL,
    degradado              boolean                  NOT NULL DEFAULT false,
    motivo_degradacion     character varying(40),
    proveedor              character varying(30)    NOT NULL,
    modelo                 character varying(100),
    fuentes                character varying(300),
    id_usuario_solicitante bigint,
    fecha_generacion       timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT roadmap_versiones_pkey PRIMARY KEY (id),
    CONSTRAINT roadmap_versiones_emprendimiento_fkey
        FOREIGN KEY (id_emprendimiento) REFERENCES public.emprendimientos (id),
    CONSTRAINT roadmap_versiones_solicitante_fkey
        FOREIGN KEY (id_usuario_solicitante) REFERENCES public.usuarios (id_usuario),
    CONSTRAINT roadmap_versiones_numero_key UNIQUE (id_emprendimiento, numero_version),
    CONSTRAINT roadmap_versiones_numero_check CHECK (numero_version >= 1),
    CONSTRAINT roadmap_versiones_origen_check CHECK (origen IN ('IA', 'PLANTILLA'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_roadmap_versiones_vigente
    ON public.roadmap_versiones (id_emprendimiento) WHERE vigente;

CREATE TABLE IF NOT EXISTS public.roadmap_fases (
    id         bigint GENERATED ALWAYS AS IDENTITY,
    id_version bigint                 NOT NULL,
    orden      integer                NOT NULL,
    nombre     character varying(100) NOT NULL,
    objetivo   character varying(500),
    CONSTRAINT roadmap_fases_pkey PRIMARY KEY (id),
    CONSTRAINT roadmap_fases_version_fkey
        FOREIGN KEY (id_version) REFERENCES public.roadmap_versiones (id) ON DELETE CASCADE,
    CONSTRAINT roadmap_fases_orden_key UNIQUE (id_version, orden),
    CONSTRAINT roadmap_fases_orden_check CHECK (orden >= 1)
);

-- Tareas: HITO (las cierra el sistema al cumplirse el hito, RF-13) o MANUAL (las marca el emprendedor)
CREATE TABLE IF NOT EXISTS public.roadmap_tareas (
    id                      bigint GENERATED ALWAYS AS IDENTITY,
    id_fase                 bigint                   NOT NULL,
    orden                   integer                  NOT NULL,
    titulo                  character varying(200)   NOT NULL,
    descripcion             character varying(1000),
    tipo_verificacion       character varying(10)    NOT NULL,
    hito                    character varying(40),
    estado                  character varying(20)    NOT NULL DEFAULT 'PENDIENTE',
    completada_por          character varying(20),
    fecha_completada        timestamp with time zone,
    retroalimentacion       character varying(20),
    fecha_retroalimentacion timestamp with time zone,
    CONSTRAINT roadmap_tareas_pkey PRIMARY KEY (id),
    CONSTRAINT roadmap_tareas_fase_fkey
        FOREIGN KEY (id_fase) REFERENCES public.roadmap_fases (id) ON DELETE CASCADE,
    CONSTRAINT roadmap_tareas_orden_key UNIQUE (id_fase, orden),
    CONSTRAINT roadmap_tareas_orden_check CHECK (orden >= 1),
    CONSTRAINT roadmap_tareas_tipo_check CHECK (tipo_verificacion IN ('HITO', 'MANUAL')),
    CONSTRAINT roadmap_tareas_hito_check CHECK ((tipo_verificacion = 'HITO') = (hito IS NOT NULL)),
    CONSTRAINT roadmap_tareas_estado_check CHECK (estado IN ('PENDIENTE', 'COMPLETADA')),
    CONSTRAINT roadmap_tareas_completada_check CHECK ((estado = 'COMPLETADA') = (fecha_completada IS NOT NULL)),
    CONSTRAINT roadmap_tareas_completada_por_check
        CHECK (completada_por IS NULL OR completada_por IN ('SISTEMA', 'EMPRENDEDOR')),
    CONSTRAINT roadmap_tareas_retroalimentacion_check
        CHECK (retroalimentacion IS NULL OR retroalimentacion IN ('UTIL', 'NO_APLICA'))
);

CREATE INDEX IF NOT EXISTS idx_roadmap_fases_version ON public.roadmap_fases (id_version);
CREATE INDEX IF NOT EXISTS idx_roadmap_tareas_fase ON public.roadmap_tareas (id_fase);

COMMENT ON TABLE public.roadmap_versiones IS
    'Versiones del roadmap de un emprendimiento (RF-12, RF-14). La tabla heredada roadmaps no se modifica.';
COMMENT ON COLUMN public.roadmap_versiones.origen IS 'IA (proveedor externo) o PLANTILLA (plantilla base local).';
COMMENT ON COLUMN public.roadmap_versiones.degradado IS 'true si el proveedor falló y se usó la plantilla (RF-15).';
COMMENT ON COLUMN public.roadmap_versiones.fuentes IS 'Fuentes de datos usadas para generarlo (RNF-05).';
COMMENT ON COLUMN public.roadmap_tareas.hito IS 'Código del hito verificable (HitoRoadmap) en las tareas HITO.';
