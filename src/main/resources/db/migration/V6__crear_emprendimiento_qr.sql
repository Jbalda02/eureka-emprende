-- RF-06 / RF-07: código QR único y permanente por emprendimiento. Cada fila guarda el token público
-- (UUID) que va impreso en el QR y que el visitante usa para abrir la valoración sin iniciar sesión.
-- Un emprendimiento tiene a lo sumo un QR; regenerarlo reemplaza el token y el anterior deja de resolver.
-- Solo aditivo: crea la tabla y le da un QR a cada emprendimiento ya PUBLICADO. No modifica ni borra
-- datos existentes.
-- Idempotente: sirve igual sobre la base heredada recién restaurada (initdb + línea base 0 de Flyway)
-- que sobre una base donde la tabla ya se hubiera creado a mano con el script de la rama
-- feature/qr-valoracion (CREATE TABLE IF NOT EXISTS y ON CONFLICT DO NOTHING).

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

-- Relleno: un token por emprendimiento PUBLICADO que todavía no tenga QR
INSERT INTO public.emprendimiento_qr (emprendimiento_id, token_publico)
SELECT id, gen_random_uuid()::text
FROM public.emprendimientos
WHERE estado_emprendimiento = 'PUBLICADO'
ON CONFLICT (emprendimiento_id) DO NOTHING;
