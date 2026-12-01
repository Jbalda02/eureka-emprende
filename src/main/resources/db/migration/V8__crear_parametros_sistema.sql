-- RF-11b (T4.8): parámetros del sistema que el ADMINISTRADOR puede cambiar sin desplegar código. El
-- primero es el umbral de disparo de la autoevaluación (RF-10): se pide la autoevaluación cuando el
-- promedio de una valoración queda por debajo de él. Valor inicial 2.0, el que estaba fijo en el código.
-- Solo aditivo e idempotente: tabla nueva y su fila inicial (no pisa un valor ya configurado).

CREATE TABLE IF NOT EXISTS public.parametros_sistema (
    clave                   character varying(60)    NOT NULL,
    valor                   character varying(100)   NOT NULL,
    descripcion             character varying(300),
    fecha_actualizacion     timestamp with time zone NOT NULL DEFAULT now(),
    id_usuario_actualizacion bigint,
    CONSTRAINT parametros_sistema_pkey PRIMARY KEY (clave),
    CONSTRAINT parametros_sistema_usuario_fkey
        FOREIGN KEY (id_usuario_actualizacion) REFERENCES public.usuarios (id_usuario),
    CONSTRAINT parametros_sistema_valor_check CHECK (length(trim(valor)) > 0)
);

INSERT INTO public.parametros_sistema (clave, valor, descripcion)
VALUES ('umbral_autoevaluacion', '2.0',
        'Promedio de estrellas (1.0 a 5.0) por debajo del cual una valoración pide una autoevaluación')
ON CONFLICT (clave) DO NOTHING;
