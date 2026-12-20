-- Cartões, compras e faturas (ADR 0027). Uma compra não mexe no saldo: o dinheiro só sai da conta quando a fatura é
-- paga, com um lançamento PAGAMENTO_FATURA. A fatura é calculada a partir das compras, e não gravada.

CREATE TABLE cartao (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID         NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    nome              VARCHAR(100) NOT NULL,
    conta_id          UUID         NOT NULL,   -- a conta que costuma pagar a fatura
    limite            NUMERIC(12,2),
    fechamento_tipo   VARCHAR(20)  NOT NULL,
    fechamento_numero SMALLINT,
    vencimento_tipo   VARCHAR(20)  NOT NULL,
    vencimento_numero SMALLINT,
    primeira_fatura   DATE         NOT NULL,   -- mês de referência, no dia 1; antes dela o cartão não tem faturas
    arquivado         BOOLEAN      NOT NULL DEFAULT false,
    criado_em         TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT cartao_limite_check CHECK (limite IS NULL OR limite > 0),
    -- Mesmos limites de RegraDeData (ADR 0025), com os IS NOT NULL explicados na V5
    CONSTRAINT cartao_fechamento_check CHECK (
        (fechamento_tipo = 'DIA_FIXO'   AND fechamento_numero IS NOT NULL AND fechamento_numero BETWEEN 1 AND 31) OR
        (fechamento_tipo = 'DIA_UTIL'   AND fechamento_numero IS NOT NULL AND fechamento_numero BETWEEN 1 AND 15) OR
        (fechamento_tipo = 'ULTIMO_DIA' AND fechamento_numero IS NULL)
    ),
    CONSTRAINT cartao_vencimento_check CHECK (
        (vencimento_tipo = 'DIA_FIXO'   AND vencimento_numero IS NOT NULL AND vencimento_numero BETWEEN 1 AND 31) OR
        (vencimento_tipo = 'DIA_UTIL'   AND vencimento_numero IS NOT NULL AND vencimento_numero BETWEEN 1 AND 15) OR
        (vencimento_tipo = 'ULTIMO_DIA' AND vencimento_numero IS NULL)
    ),
    -- Misturar dia útil com dia do mês poderia fazer a fatura fechar depois de vencer
    CONSTRAINT cartao_mesmo_jeito_de_contar_check
        CHECK ((fechamento_tipo = 'DIA_UTIL') = (vencimento_tipo = 'DIA_UTIL')),
    CONSTRAINT cartao_primeira_fatura_check CHECK (EXTRACT(DAY FROM primeira_fatura) = 1),
    CONSTRAINT cartao_conta_fk FOREIGN KEY (conta_id, user_id) REFERENCES conta (id, user_id),
    -- Alvo das chaves estrangeiras de compra, fatura e recorrencia: tudo é do mesmo usuário do cartão
    CONSTRAINT cartao_id_user_id_key UNIQUE (id, user_id)
);

CREATE INDEX cartao_user_id_idx  ON cartao (user_id);
CREATE INDEX cartao_conta_id_idx ON cartao (conta_id);

-- Uma compra parcelada é uma linha só: o valor de cada parcela é calculado.
CREATE TABLE compra (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID          NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    cartao_id        UUID          NOT NULL,
    tipo             VARCHAR(20)   NOT NULL,
    valor            NUMERIC(12,2) NOT NULL,   -- o total, e não o da parcela; com sinal: − compra, + estorno
    parcelas         SMALLINT      NOT NULL,
    data             DATE          NOT NULL,
    descricao        VARCHAR(255),
    categoria_id     UUID,
    tipo_categoria   VARCHAR(20)   NOT NULL DEFAULT 'DESPESA',   -- fixo; existe só para a chave de categoria
    primeira_fatura  DATE          NOT NULL,   -- meses de referência da primeira e da última parcela, no dia 1
    ultima_fatura    DATE          NOT NULL,
    fatura_escolhida BOOLEAN       NOT NULL DEFAULT false,   -- a pessoa escolheu a fatura: o app não a recalcula
    criado_em        TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT compra_tipo_check CHECK (tipo IN ('COMPRA', 'ESTORNO')),
    CONSTRAINT compra_sinal_check CHECK (
        (tipo = 'COMPRA'  AND valor < 0) OR
        (tipo = 'ESTORNO' AND valor > 0)
    ),
    CONSTRAINT compra_parcelas_check CHECK (parcelas BETWEEN 1 AND 48),
    CONSTRAINT compra_estorno_check CHECK (tipo <> 'ESTORNO' OR parcelas = 1),
    CONSTRAINT compra_primeira_fatura_check CHECK (EXTRACT(DAY FROM primeira_fatura) = 1),
    CONSTRAINT compra_ultima_fatura_check
        CHECK (EXTRACT(DAY FROM ultima_fatura) = 1 AND ultima_fatura >= primeira_fatura),
    CONSTRAINT compra_tipo_categoria_check CHECK (tipo_categoria = 'DESPESA'),
    CONSTRAINT compra_cartao_fk FOREIGN KEY (cartao_id, user_id) REFERENCES cartao (id, user_id),
    -- O tipo da compra não é um tipo de categoria; tipo_categoria faz o banco recusar categoria de receita
    CONSTRAINT compra_categoria_fk
        FOREIGN KEY (categoria_id, user_id, tipo_categoria) REFERENCES categoria (id, user_id, tipo),
    -- Alvo da chave estrangeira de recorrencia_ocorrencia
    CONSTRAINT compra_id_user_id_key UNIQUE (id, user_id)
);

CREATE INDEX compra_user_id_idx                   ON compra (user_id);
CREATE INDEX compra_cartao_id_primeira_fatura_idx ON compra (cartao_id, primeira_fatura);
CREATE INDEX compra_categoria_id_idx              ON compra (categoria_id) WHERE categoria_id IS NOT NULL;

-- Só existe linha quando a pessoa ajusta uma data ou paga. O total nunca é gravado: é a soma das compras.
CREATE TABLE fatura (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID        NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    cartao_id           UUID        NOT NULL,
    mes_referencia      DATE        NOT NULL,   -- o mês do vencimento pela regra, e não o do dia em que caiu
    fechamento_ajustado DATE,
    vencimento_ajustado DATE,
    lancamento_id       UUID,                   -- o pagamento; preenchido, a fatura está paga
    criado_em           TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT fatura_mes_check CHECK (EXTRACT(DAY FROM mes_referencia) = 1),
    CONSTRAINT fatura_mes_key UNIQUE (cartao_id, mes_referencia),
    CONSTRAINT fatura_lancamento_key UNIQUE (lancamento_id),
    CONSTRAINT fatura_cartao_fk
        FOREIGN KEY (cartao_id, user_id) REFERENCES cartao (id, user_id) ON DELETE CASCADE,
    -- Excluir o pagamento reabre a fatura e mantém as datas ajustadas. A coluna entre parênteses é obrigatória,
    -- como na V5: sem ela o Postgres anularia também user_id.
    CONSTRAINT fatura_lancamento_fk
        FOREIGN KEY (lancamento_id, user_id) REFERENCES lancamento (id, user_id) ON DELETE SET NULL (lancamento_id)
);

CREATE INDEX fatura_user_id_idx ON fatura (user_id);

-- O pagamento da fatura não aceita categoria: lancamento_categoria_fk inclui o tipo, e nenhuma categoria tem este.
ALTER TABLE lancamento
    DROP CONSTRAINT lancamento_tipo_check,
    DROP CONSTRAINT lancamento_sinal_check,
    ADD CONSTRAINT lancamento_tipo_check
        CHECK (tipo IN ('RECEITA', 'DESPESA', 'TRANSFERENCIA', 'SALDO_INICIAL', 'PAGAMENTO_FATURA')),
    ADD CONSTRAINT lancamento_sinal_check CHECK (
        (tipo = 'RECEITA'          AND valor > 0) OR
        (tipo = 'DESPESA'          AND valor < 0) OR
        (tipo = 'TRANSFERENCIA'    AND valor <> 0) OR
        (tipo = 'PAGAMENTO_FATURA' AND valor < 0) OR
        tipo = 'SALDO_INICIAL'
    );

-- Uma recorrência cai em uma conta ou em um cartão. As que já existem têm conta e continuam válidas.
ALTER TABLE recorrencia
    ALTER COLUMN conta_id DROP NOT NULL,
    ADD COLUMN cartao_id UUID,
    ADD CONSTRAINT recorrencia_cartao_fk FOREIGN KEY (cartao_id, user_id) REFERENCES cartao (id, user_id),
    ADD CONSTRAINT recorrencia_conta_ou_cartao_check CHECK (num_nonnulls(conta_id, cartao_id) = 1),
    ADD CONSTRAINT recorrencia_cartao_despesa_check CHECK (cartao_id IS NULL OR tipo = 'DESPESA');

CREATE INDEX recorrencia_cartao_id_idx ON recorrencia (cartao_id) WHERE cartao_id IS NOT NULL;

-- Confirmar no cartão cria uma compra no lugar do lançamento. Excluir a compra deixa o previsto pendente de novo.
ALTER TABLE recorrencia_ocorrencia
    DROP CONSTRAINT recorrencia_ocorrencia_pulada_check,
    ADD COLUMN compra_id UUID,
    ADD CONSTRAINT recorrencia_ocorrencia_compra_key UNIQUE (compra_id),
    ADD CONSTRAINT recorrencia_ocorrencia_compra_fk
        FOREIGN KEY (compra_id, user_id) REFERENCES compra (id, user_id) ON DELETE SET NULL (compra_id),
    ADD CONSTRAINT recorrencia_ocorrencia_situacao_check
        CHECK (num_nonnulls(lancamento_id, compra_id) + pulada::int <= 1);
