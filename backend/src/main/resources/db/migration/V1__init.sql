CREATE TABLE usuario (
     id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
     email     VARCHAR(255) NOT NULL UNIQUE,
     nome      VARCHAR(150) NOT NULL,
     criado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);