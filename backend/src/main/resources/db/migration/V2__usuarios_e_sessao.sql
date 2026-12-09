-- Usuários: colunas de login (Google e senha) e aprovação.
ALTER TABLE usuario
    ADD COLUMN url_foto          VARCHAR(500),
    ADD COLUMN google_sub        VARCHAR(255),
    ADD COLUMN hash_senha        VARCHAR(255),
    ADD COLUMN senha_temporaria  BOOLEAN     NOT NULL DEFAULT false,
    ADD COLUMN tentativas_falhas INT         NOT NULL DEFAULT 0,
    ADD COLUMN bloqueado_ate     TIMESTAMPTZ,
    ADD COLUMN papel             VARCHAR(20) NOT NULL DEFAULT 'USUARIO',
    ADD COLUMN situacao          VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    ADD COLUMN versao_token      INT         NOT NULL DEFAULT 0,
    ADD COLUMN aprovado_em       TIMESTAMPTZ,
    ADD COLUMN aprovado_por      UUID REFERENCES usuario (id) ON DELETE SET NULL;

ALTER TABLE usuario
    ADD CONSTRAINT usuario_google_sub_key UNIQUE (google_sub),
    ADD CONSTRAINT usuario_papel_check    CHECK (papel IN ('USUARIO', 'ADMIN')),
    ADD CONSTRAINT usuario_situacao_check CHECK (situacao IN ('PENDENTE', 'APROVADO', 'RECUSADO', 'BLOQUEADO')),
    ADD CONSTRAINT usuario_credencial_check CHECK (google_sub IS NOT NULL OR hash_senha IS NOT NULL);

-- E-mail único sem diferenciar maiúsculas; substitui o UNIQUE da V1
ALTER TABLE usuario DROP CONSTRAINT usuario_email_key;
CREATE UNIQUE INDEX usuario_email_lower_key ON usuario (lower(email));

CREATE TABLE token_renovacao (
     id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id           UUID        NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
     hash_token        CHAR(64)    NOT NULL UNIQUE,   -- SHA-256 em hex
     familia_id        UUID        NOT NULL,
     criado_em         TIMESTAMPTZ NOT NULL DEFAULT now(),
     expira_em         TIMESTAMPTZ NOT NULL,          -- 7 dias desde a última renovação
     familia_expira_em TIMESTAMPTZ NOT NULL,          -- 30 dias desde o login
     revogado_em       TIMESTAMPTZ,
     substituido_por   UUID REFERENCES token_renovacao (id)
);

CREATE INDEX token_renovacao_familia_id_idx ON token_renovacao (familia_id);
CREATE INDEX token_renovacao_user_id_idx    ON token_renovacao (user_id);
