-- Recorrências de conta (ADR 0026). O previsto de cada mês é calculado na hora, a partir da recorrência; só vira
-- linha em recorrencia_ocorrencia quando a pessoa confirma, pula ou ajusta a data daquele mês.

CREATE TABLE recorrencia (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID          NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    conta_id     UUID          NOT NULL,
    categoria_id UUID,
    nome         VARCHAR(100)  NOT NULL,
    tipo         VARCHAR(20)   NOT NULL,   -- não muda depois de criado, como frequencia, mes_do_ano e inicio
    valor        NUMERIC(12,2) NOT NULL,   -- com sinal, como em lancamento: + receita, − despesa
    frequencia   VARCHAR(20)   NOT NULL,
    mes_do_ano   SMALLINT,                 -- só na anual: o mês do ano em que cai
    regra_tipo   VARCHAR(20)   NOT NULL,
    regra_numero SMALLINT,
    inicio       DATE          NOT NULL,   -- primeiro mês de referência, sempre no dia 1
    fim          DATE,                     -- último mês de referência, inclusive, sempre no dia 1
    criado_em    TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT recorrencia_tipo_check CHECK (tipo IN ('RECEITA', 'DESPESA')),
    CONSTRAINT recorrencia_sinal_check CHECK (
        (tipo = 'RECEITA' AND valor > 0) OR
        (tipo = 'DESPESA' AND valor < 0)
    ),
    -- Os IS NOT NULL são necessários: NULL BETWEEN dá nulo, e um CHECK nulo é aceito, não recusado
    CONSTRAINT recorrencia_frequencia_check CHECK (
        (frequencia = 'MENSAL' AND mes_do_ano IS NULL) OR
        (frequencia = 'ANUAL'  AND mes_do_ano IS NOT NULL AND mes_do_ano BETWEEN 1 AND 12)
    ),
    -- Mesmos limites de RegraDeData (ADR 0025)
    CONSTRAINT recorrencia_regra_check CHECK (
        (regra_tipo = 'DIA_FIXO'   AND regra_numero IS NOT NULL AND regra_numero BETWEEN 1 AND 31) OR
        (regra_tipo = 'DIA_UTIL'   AND regra_numero IS NOT NULL AND regra_numero BETWEEN 1 AND 15) OR
        (regra_tipo = 'ULTIMO_DIA' AND regra_numero IS NULL)
    ),
    CONSTRAINT recorrencia_inicio_check CHECK (EXTRACT(DAY FROM inicio) = 1),
    CONSTRAINT recorrencia_fim_check CHECK (fim IS NULL OR (EXTRACT(DAY FROM fim) = 1 AND fim >= inicio)),
    CONSTRAINT recorrencia_conta_fk FOREIGN KEY (conta_id, user_id) REFERENCES conta (id, user_id),
    -- Com user_id e tipo, o banco recusa categoria de outro usuário ou de tipo diferente, como em lancamento
    CONSTRAINT recorrencia_categoria_fk
        FOREIGN KEY (categoria_id, user_id, tipo) REFERENCES categoria (id, user_id, tipo),
    -- Alvo da chave estrangeira de recorrencia_ocorrencia: a ocorrência é do mesmo usuário da recorrência
    CONSTRAINT recorrencia_id_user_id_key UNIQUE (id, user_id)
);

CREATE INDEX recorrencia_user_id_idx      ON recorrencia (user_id);
CREATE INDEX recorrencia_conta_id_idx     ON recorrencia (conta_id);
CREATE INDEX recorrencia_categoria_id_idx ON recorrencia (categoria_id) WHERE categoria_id IS NOT NULL;

-- Alvo da chave estrangeira de recorrencia_ocorrencia: o lançamento é do mesmo usuário da ocorrência
ALTER TABLE lancamento
    ADD CONSTRAINT lancamento_id_user_id_key UNIQUE (id, user_id);

-- Uma linha por mês em que algo aconteceu com o previsto. Sem lançamento e sem pulo, o previsto está pendente.
CREATE TABLE recorrencia_ocorrencia (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID        NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    recorrencia_id UUID        NOT NULL,
    mes_referencia DATE        NOT NULL,   -- o mês da regra, e não o do dia em que caiu
    lancamento_id  UUID,                   -- preenchido ao confirmar
    pulada         BOOLEAN     NOT NULL DEFAULT false,
    data_ajustada  DATE,                   -- o dia escolhido pela pessoa no lugar do calculado
    criado_em      TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT recorrencia_ocorrencia_mes_check CHECK (EXTRACT(DAY FROM mes_referencia) = 1),
    CONSTRAINT recorrencia_ocorrencia_pulada_check CHECK (NOT (pulada AND lancamento_id IS NOT NULL)),
    -- Impede confirmar o mesmo mês duas vezes
    CONSTRAINT recorrencia_ocorrencia_mes_key UNIQUE (recorrencia_id, mes_referencia),
    CONSTRAINT recorrencia_ocorrencia_lancamento_key UNIQUE (lancamento_id),
    CONSTRAINT recorrencia_ocorrencia_recorrencia_fk
        FOREIGN KEY (recorrencia_id, user_id) REFERENCES recorrencia (id, user_id) ON DELETE CASCADE,
    -- Excluir o lançamento anula só lancamento_id, e o previsto volta a esperar confirmação. Sem a coluna entre
    -- parênteses, o Postgres anularia também user_id, que é NOT NULL, e a exclusão do lançamento daria erro.
    CONSTRAINT recorrencia_ocorrencia_lancamento_fk
        FOREIGN KEY (lancamento_id, user_id) REFERENCES lancamento (id, user_id) ON DELETE SET NULL (lancamento_id)
);

CREATE INDEX recorrencia_ocorrencia_user_id_idx ON recorrencia_ocorrencia (user_id);
