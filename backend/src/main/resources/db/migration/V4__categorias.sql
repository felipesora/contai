-- Categorias de receita e despesa, por usuário (ADR 0024).

CREATE TABLE categoria (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id   UUID         NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    nome      VARCHAR(100) NOT NULL,
    tipo      VARCHAR(20)  NOT NULL,   -- não muda depois de criado
    arquivada BOOLEAN      NOT NULL DEFAULT false,
    criado_em TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT categoria_tipo_check CHECK (tipo IN ('RECEITA', 'DESPESA')),
    -- Alvo da chave estrangeira de lancamento: com user_id e tipo, o banco recusa categoria de outro usuário
    -- ou de tipo diferente do lançamento
    CONSTRAINT categoria_id_user_id_tipo_key UNIQUE (id, user_id, tipo)
);

-- Nome único por tipo, sem diferenciar maiúsculas e contando as arquivadas. Também atende a listagem por usuário.
CREATE UNIQUE INDEX categoria_user_id_tipo_nome_key ON categoria (user_id, tipo, lower(nome));

-- Aceita nulo: "sem categoria", lançamentos já existentes e a versão anterior do app, que grava sem a coluna
ALTER TABLE lancamento
    ADD COLUMN categoria_id UUID;

-- Com categoria_id nulo a chave não é verificada. Transferência e saldo inicial nunca casam com uma categoria,
-- porque nenhuma tem esses tipos.
ALTER TABLE lancamento
    ADD CONSTRAINT lancamento_categoria_fk
        FOREIGN KEY (categoria_id, user_id, tipo) REFERENCES categoria (id, user_id, tipo);

CREATE INDEX lancamento_categoria_id_idx ON lancamento (categoria_id) WHERE categoria_id IS NOT NULL;

-- Lista inicial para quem já foi aprovado. Usa aprovado_em, e não a situação, para incluir quem está bloqueado
-- depois de aprovado: ao ser desbloqueado ele volta direto para APROVADO, sem passar pela aprovação.
-- A mesma lista está em db/dev/R__usuario_dev.sql.
INSERT INTO categoria (user_id, tipo, nome)
SELECT u.id, l.tipo, l.nome
FROM usuario u
CROSS JOIN (VALUES
    ('DESPESA', 'Moradia'),
    ('DESPESA', 'Mercado'),
    ('DESPESA', 'Restaurantes e delivery'),
    ('DESPESA', 'Transporte'),
    ('DESPESA', 'Saúde'),
    ('DESPESA', 'Educação'),
    ('DESPESA', 'Lazer'),
    ('DESPESA', 'Assinaturas'),
    ('DESPESA', 'Compras pessoais'),
    ('DESPESA', 'Impostos e taxas'),
    ('RECEITA', 'Salário'),
    ('RECEITA', 'Renda extra'),
    ('RECEITA', 'Rendimentos'),
    ('RECEITA', 'Presentes')
) AS l (tipo, nome)
WHERE u.aprovado_em IS NOT NULL;
