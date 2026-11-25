-- RF-36 / RNF-08: tokens de un solo uso para restablecer la contraseña.
-- Solo se guarda el hash SHA-256 (64 caracteres hexadecimales) del token; el token en claro
-- viaja únicamente en el enlace enviado por correo y nunca se persiste.
-- La vigencia máxima de 30 minutos (RNF-08) también se garantiza con una restricción CHECK.

CREATE TABLE IF NOT EXISTS public.tokens_restablecimiento_contrasena (
    id               bigint GENERATED ALWAYS AS IDENTITY,
    id_usuario       bigint                   NOT NULL,
    token_hash       character varying(64)    NOT NULL,
    fecha_creacion   timestamp with time zone NOT NULL,
    fecha_expiracion timestamp with time zone NOT NULL,
    fecha_uso        timestamp with time zone,
    CONSTRAINT tokens_restablecimiento_contrasena_pkey PRIMARY KEY (id),
    CONSTRAINT tokens_restablecimiento_contrasena_usuario_fkey
        FOREIGN KEY (id_usuario) REFERENCES public.usuarios (id_usuario) ON DELETE CASCADE,
    CONSTRAINT tokens_restablecimiento_contrasena_hash_key UNIQUE (token_hash),
    CONSTRAINT tokens_restablecimiento_contrasena_vigencia_check
        CHECK (fecha_expiracion > fecha_creacion
               AND fecha_expiracion <= fecha_creacion + INTERVAL '30 minutes')
);

CREATE INDEX IF NOT EXISTS idx_tokens_restablecimiento_usuario
    ON public.tokens_restablecimiento_contrasena (id_usuario);

COMMENT ON TABLE public.tokens_restablecimiento_contrasena IS
    'Tokens de recuperación de contraseña (RF-36). Vigencia máxima de 30 minutos y un solo uso (RNF-08).';
COMMENT ON COLUMN public.tokens_restablecimiento_contrasena.token_hash IS
    'SHA-256 en hexadecimal del token enviado por correo; el token en claro no se guarda.';
COMMENT ON COLUMN public.tokens_restablecimiento_contrasena.fecha_uso IS
    'Momento en que el token se usó con éxito; NULL mientras siga pendiente.';
