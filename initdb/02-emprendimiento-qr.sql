CREATE TABLE IF NOT EXISTS public.emprendimiento_qr (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    emprendimiento_id bigint NOT NULL UNIQUE,
    token_publico varchar(36) NOT NULL UNIQUE,
    estado_qr varchar(20) NOT NULL DEFAULT 'ACTIVO',
    fecha_creacion timestamp with time zone NOT NULL DEFAULT now(),
    fecha_revocacion timestamp with time zone,
    CONSTRAINT fk_emprendimiento_qr_emprendimiento
        FOREIGN KEY (emprendimiento_id)
        REFERENCES public.emprendimientos (id)
        ON UPDATE NO ACTION
        ON DELETE CASCADE,
    CONSTRAINT ck_emprendimiento_qr_estado
        CHECK (estado_qr IN ('ACTIVO', 'SUSPENDIDO', 'REVOCADO'))
);

INSERT INTO public.emprendimiento_qr (emprendimiento_id, token_publico)
SELECT id, gen_random_uuid()::text
FROM public.emprendimientos
WHERE estado_emprendimiento = 'PUBLICADO'
ON CONFLICT (emprendimiento_id) DO NOTHING;
