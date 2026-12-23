-- Quanto um produto de investimento vale, digitado pela pessoa (ADR 0030). Não é lançamento: nenhum dinheiro entrou nem
-- saiu. O produto continua sendo uma linha de conta, e as que já existem ficam como estão, sem nenhum valor informado.
CREATE TABLE valor_produto (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID          NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    conta_id     UUID          NOT NULL,
    valor        NUMERIC(12,2) NOT NULL,   -- líquido: o que cairia na conta
    data         DATE          NOT NULL,
    informado_em TIMESTAMPTZ   NOT NULL DEFAULT now(),   -- no mesmo dia, separa o que veio antes do que veio depois

    CONSTRAINT valor_produto_valor_check CHECK (valor >= 0),
    CONSTRAINT valor_produto_data_key UNIQUE (conta_id, data),
    CONSTRAINT valor_produto_conta_fk
        FOREIGN KEY (conta_id, user_id) REFERENCES conta (id, user_id) ON DELETE CASCADE
);

CREATE INDEX valor_produto_user_id_idx ON valor_produto (user_id);
