-- RF-02: catálogos administrables del perfil de emprendedor: sector o industria, etapa del
-- emprendimiento y objetivo principal a corto plazo. Se administran desde /v1/catalogos (solo
-- ADMINISTRADOR). Tablas nuevas con sus valores iniciales; no toca datos existentes.
-- No se reutiliza "categorias": es la taxonomía de la vitrina pública (varias por emprendimiento y
-- con imagen obligatoria); el sector del emprendedor es un único valor para personalizar la IA.

CREATE TABLE IF NOT EXISTS public.sectores_emprendimiento (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    nombre         character varying(100)   NOT NULL,
    descripcion    character varying(255),
    orden          integer                  NOT NULL DEFAULT 0,
    activo         boolean                  NOT NULL DEFAULT true,
    fecha_creacion timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT sectores_emprendimiento_pkey PRIMARY KEY (id),
    CONSTRAINT sectores_emprendimiento_orden_check CHECK (orden >= 0),
    CONSTRAINT sectores_emprendimiento_nombre_check CHECK (length(trim(nombre)) > 0)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sectores_emprendimiento_nombre
    ON public.sectores_emprendimiento (lower(nombre));

CREATE TABLE IF NOT EXISTS public.etapas_emprendimiento (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    nombre         character varying(100)   NOT NULL,
    descripcion    character varying(255),
    orden          integer                  NOT NULL DEFAULT 0,
    activo         boolean                  NOT NULL DEFAULT true,
    fecha_creacion timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT etapas_emprendimiento_pkey PRIMARY KEY (id),
    CONSTRAINT etapas_emprendimiento_orden_check CHECK (orden >= 0),
    CONSTRAINT etapas_emprendimiento_nombre_check CHECK (length(trim(nombre)) > 0)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_etapas_emprendimiento_nombre
    ON public.etapas_emprendimiento (lower(nombre));

CREATE TABLE IF NOT EXISTS public.objetivos_emprendimiento (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    nombre         character varying(100)   NOT NULL,
    descripcion    character varying(255),
    orden          integer                  NOT NULL DEFAULT 0,
    activo         boolean                  NOT NULL DEFAULT true,
    fecha_creacion timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT objetivos_emprendimiento_pkey PRIMARY KEY (id),
    CONSTRAINT objetivos_emprendimiento_orden_check CHECK (orden >= 0),
    CONSTRAINT objetivos_emprendimiento_nombre_check CHECK (length(trim(nombre)) > 0)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_objetivos_emprendimiento_nombre
    ON public.objetivos_emprendimiento (lower(nombre));

COMMENT ON TABLE public.sectores_emprendimiento IS 'Catálogo de sectores o industrias del perfil de emprendedor (RF-02).';
COMMENT ON TABLE public.etapas_emprendimiento IS 'Catálogo de etapas del emprendimiento del perfil de emprendedor (RF-02).';
COMMENT ON TABLE public.objetivos_emprendimiento IS 'Catálogo de objetivos principales a corto plazo del perfil de emprendedor (RF-02).';

-- Valores iniciales (idempotente: no duplica si el nombre ya existe)
INSERT INTO public.sectores_emprendimiento (nombre, orden)
SELECT v.nombre, v.orden
FROM (VALUES ('Agroindustria y alimentos', 1),
             ('Arte, cultura y entretenimiento', 2),
             ('Comercio y venta al por menor', 3),
             ('Construcción e inmobiliaria', 4),
             ('Educación y formación', 5),
             ('Finanzas y seguros', 6),
             ('Manufactura', 7),
             ('Moda, textiles y accesorios', 8),
             ('Salud y bienestar', 9),
             ('Servicios profesionales', 10),
             ('Tecnología y software', 11),
             ('Turismo, hotelería y gastronomía', 12),
             ('Transporte y logística', 13),
             ('Sostenibilidad y medio ambiente', 14),
             ('Otro', 99)) AS v(nombre, orden)
WHERE NOT EXISTS (SELECT 1 FROM public.sectores_emprendimiento s WHERE lower(s.nombre) = lower(v.nombre));

INSERT INTO public.etapas_emprendimiento (nombre, descripcion, orden)
SELECT v.nombre, v.descripcion, v.orden
FROM (VALUES ('Idea', 'Tienes la idea y aún no la pruebas con clientes', 1),
             ('Validación', 'Pruebas la idea con clientes reales', 2),
             ('Puesta en marcha', 'Ya vendes, con tus primeros clientes', 3),
             ('Crecimiento', 'Tus ventas aumentan y buscas escalar', 4),
             ('Consolidación', 'Tu negocio es estable y rentable', 5)) AS v(nombre, descripcion, orden)
WHERE NOT EXISTS (SELECT 1 FROM public.etapas_emprendimiento e WHERE lower(e.nombre) = lower(v.nombre));

INSERT INTO public.objetivos_emprendimiento (nombre, orden)
SELECT v.nombre, v.orden
FROM (VALUES ('Validar mi idea con clientes', 1),
             ('Conseguir mis primeros clientes', 2),
             ('Aumentar mis ventas', 3),
             ('Obtener financiamiento', 4),
             ('Formalizar mi negocio', 5),
             ('Fortalecer mi presencia digital', 6),
             ('Ampliar mi equipo', 7),
             ('Mejorar mis procesos y operaciones', 8),
             ('Llegar a nuevos mercados', 9)) AS v(nombre, orden)
WHERE NOT EXISTS (SELECT 1 FROM public.objetivos_emprendimiento o WHERE lower(o.nombre) = lower(v.nombre));
