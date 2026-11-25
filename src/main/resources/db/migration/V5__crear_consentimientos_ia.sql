-- RF-38 / RNF-16: registro verificable y auditable del consentimiento para tratar datos del
-- emprendedor con un proveedor externo de IA. Cada decisión (aceptar, rechazar, revocar) es una fila
-- NUEVA con usuario, versión del documento, alcance, resultado y fecha y hora; la aplicación nunca
-- modifica ni borra filas. El consentimiento vigente es la fila más reciente del usuario.
-- Tabla nueva: no modifica datos existentes. Sin ON DELETE CASCADE: el historial es de auditoría.

CREATE TABLE IF NOT EXISTS public.consentimientos_ia (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    id_usuario     bigint                   NOT NULL,
    version        character varying(20)    NOT NULL,
    alcance        character varying(200)   NOT NULL,
    resultado      character varying(20)    NOT NULL,
    fecha_decision timestamp with time zone NOT NULL,
    CONSTRAINT consentimientos_ia_pkey PRIMARY KEY (id),
    CONSTRAINT consentimientos_ia_usuario_fkey
        FOREIGN KEY (id_usuario) REFERENCES public.usuarios (id_usuario),
    CONSTRAINT consentimientos_ia_resultado_check
        CHECK (resultado IN ('ACEPTADO', 'RECHAZADO', 'REVOCADO')),
    CONSTRAINT consentimientos_ia_version_check CHECK (length(trim(version)) > 0),
    CONSTRAINT consentimientos_ia_alcance_check CHECK (length(trim(alcance)) > 0)
);

CREATE INDEX IF NOT EXISTS idx_consentimientos_ia_usuario_fecha
    ON public.consentimientos_ia (id_usuario, fecha_decision DESC, id DESC);

COMMENT ON TABLE public.consentimientos_ia IS
    'Historial de decisiones de consentimiento para IA (RF-38, RNF-16). Solo se insertan filas.';
COMMENT ON COLUMN public.consentimientos_ia.alcance IS
    'Funciones cubiertas, separadas por coma (p. ej. ROADMAP,ASISTENTE).';
COMMENT ON COLUMN public.consentimientos_ia.resultado IS
    'ACEPTADO, RECHAZADO o REVOCADO.';
