-- Usuários: login com e-mail e senha, aprovação e controle de sessão (ADR 0018).
ALTER TABLE usuario
    ADD COLUMN url_foto          VARCHAR(500),
    ADD COLUMN hash_senha        VARCHAR(255),
    ADD COLUMN senha_temporaria  BOOLEAN     NOT NULL DEFAULT false,
    ADD COLUMN tentativas_falhas INT         NOT NULL DEFAULT 0,
    ADD COLUMN bloqueado_ate     TIMESTAMPTZ,              -- login travado por erros de senha até esta hora
    ADD COLUMN papel             VARCHAR(20) NOT NULL DEFAULT 'USUARIO',
    ADD COLUMN situacao          VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    ADD COLUMN versao_token      INT         NOT NULL DEFAULT 0,
    ADD COLUMN aprovado_em       TIMESTAMPTZ,
    ADD COLUMN aprovado_por      UUID REFERENCES usuario (id) ON DELETE SET NULL;

-- Linhas criadas antes desta migration (só o usuário fixo do perfil dev) recebem uma senha aleatória
-- que ninguém conhece, para o NOT NULL valer; o seed de dev (db/dev) define a senha conhecida depois.
UPDATE usuario
SET hash_senha = '{noop}' || gen_random_uuid()
WHERE hash_senha IS NULL;

ALTER TABLE usuario
    ALTER COLUMN hash_senha SET NOT NULL;

ALTER TABLE usuario
    ADD CONSTRAINT usuario_papel_check    CHECK (papel IN ('USUARIO', 'ADMIN')),
    ADD CONSTRAINT usuario_situacao_check CHECK (situacao IN ('PENDENTE', 'APROVADO', 'RECUSADO', 'BLOQUEADO'));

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
