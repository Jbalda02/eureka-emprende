-- Sprint 5 (T5.7, T5.8; RF-18 a RF-21, RF-33, RNF-05): conversaciones del asistente, sus mensajes y el
-- registro de cada uso de IA, que también sirve para el límite de mensajes por usuario (RF-21).
-- Solo aditivo e idempotente: tablas nuevas, no modifica datos existentes.
--
-- Reversión (borra solo lo creado aquí):
--   DROP TABLE IF EXISTS public.asistente_mensajes, public.asistente_conversaciones, public.consumos_ia;

CREATE TABLE IF NOT EXISTS public.asistente_conversaciones (
    id                  bigint GENERATED ALWAYS AS IDENTITY,
    id_usuario          bigint                   NOT NULL,
    id_emprendimiento   bigint,
    titulo              character varying(80)    NOT NULL,
    fecha_creacion      timestamp with time zone NOT NULL DEFAULT now(),
    fecha_actualizacion timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT asistente_conversaciones_pkey PRIMARY KEY (id),
    CONSTRAINT asistente_conversaciones_usuario_fkey
        FOREIGN KEY (id_usuario) REFERENCES public.usuarios (id_usuario),
    CONSTRAINT asistente_conversaciones_emprendimiento_fkey
        FOREIGN KEY (id_emprendimiento) REFERENCES public.emprendimientos (id)
);

CREATE INDEX IF NOT EXISTS idx_asistente_conversaciones_usuario
    ON public.asistente_conversaciones (id_usuario, fecha_actualizacion DESC);

CREATE TABLE IF NOT EXISTS public.asistente_mensajes (
    id              bigint GENERATED ALWAYS AS IDENTITY,
    id_conversacion bigint                   NOT NULL,
    rol             character varying(20)    NOT NULL,
    contenido       text                     NOT NULL,
    origen          character varying(20),
    degradado       boolean                  NOT NULL DEFAULT false,
    fecha           timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT asistente_mensajes_pkey PRIMARY KEY (id),
    CONSTRAINT asistente_mensajes_conversacion_fkey
        FOREIGN KEY (id_conversacion) REFERENCES public.asistente_conversaciones (id) ON DELETE CASCADE,
    CONSTRAINT asistente_mensajes_rol_check CHECK (rol IN ('USUARIO', 'ASISTENTE')),
    CONSTRAINT asistente_mensajes_origen_check CHECK (origen IS NULL OR origen IN ('IA', 'PLANTILLA')),
    CONSTRAINT asistente_mensajes_contenido_check CHECK (length(contenido) BETWEEN 1 AND 8000)
);

CREATE INDEX IF NOT EXISTS idx_asistente_mensajes_conversacion
    ON public.asistente_mensajes (id_conversacion, fecha, id);

-- Una fila por cada uso de IA (roadmap o asistente), con proveedor real, plantilla o degradado
CREATE TABLE IF NOT EXISTS public.consumos_ia (
    id                 bigint GENERATED ALWAYS AS IDENTITY,
    id_usuario         bigint,
    id_emprendimiento  bigint,
    modulo             character varying(20)    NOT NULL,
    operacion          character varying(40)    NOT NULL,
    proveedor          character varying(30)    NOT NULL,
    modelo             character varying(100),
    resultado          character varying(30)    NOT NULL,
    motivo_degradacion character varying(40),
    tokens_entrada     integer,
    tokens_salida      integer,
    latencia_ms        integer,
    fuentes            character varying(300),
    fecha              timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT consumos_ia_pkey PRIMARY KEY (id),
    CONSTRAINT consumos_ia_usuario_fkey FOREIGN KEY (id_usuario) REFERENCES public.usuarios (id_usuario),
    CONSTRAINT consumos_ia_emprendimiento_fkey
        FOREIGN KEY (id_emprendimiento) REFERENCES public.emprendimientos (id),
    CONSTRAINT consumos_ia_modulo_check CHECK (modulo IN ('ROADMAP', 'ASISTENTE'))
);

CREATE INDEX IF NOT EXISTS idx_consumos_ia_usuario_modulo_fecha
    ON public.consumos_ia (id_usuario, modulo, fecha DESC);

COMMENT ON TABLE public.asistente_conversaciones IS 'Conversaciones del asistente (RF-18, RF-20).';
COMMENT ON TABLE public.asistente_mensajes IS 'Mensajes del usuario y del asistente (RF-20).';
COMMENT ON COLUMN public.asistente_mensajes.degradado IS 'true si el proveedor falló y se respondió con la plantilla (RF-15).';
COMMENT ON TABLE public.consumos_ia IS
    'Registro de cada uso de IA: usuario, emprendimiento, proveedor, modelo, tokens, latencia y fuentes (RF-33, RNF-05). Base del límite de RF-21.';
