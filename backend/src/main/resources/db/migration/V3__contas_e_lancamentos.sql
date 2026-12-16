-- Contas e lançamentos (ADR 0022). O saldo não é guardado: é a soma de lancamento.valor da conta (ADR 0011).
-- A coluna categoria_id entra numa migration própria, junto com o módulo de categorias.

CREATE TABLE conta (
     id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id         UUID          NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
     nome            VARCHAR(100)  NOT NULL,
     tipo            VARCHAR(20)   NOT NULL,
     instituicao     VARCHAR(100),
     produto         VARCHAR(100),                 -- CDB, Tesouro, ações...; só em conta de investimento
     saldo_informado NUMERIC(12,2) NOT NULL,       -- "quanto tem nessa conta hoje", digitado pela pessoa
     data_referencia DATE          NOT NULL,       -- o dia em que o saldo_informado foi informado
     arquivada       BOOLEAN       NOT NULL DEFAULT false,
     criado_em       TIMESTAMPTZ   NOT NULL DEFAULT now(),

     CONSTRAINT conta_tipo_check    CHECK (tipo IN ('CORRENTE', 'POUPANCA', 'DINHEIRO', 'INVESTIMENTO')),
     CONSTRAINT conta_produto_check CHECK (produto IS NULL OR tipo = 'INVESTIMENTO'),
     -- Alvo da chave estrangeira composta de lancamento: garante que o lançamento e a conta são do mesmo usuário
     CONSTRAINT conta_id_user_id_key UNIQUE (id, user_id)
);

CREATE INDEX conta_user_id_idx ON conta (user_id);

CREATE TABLE lancamento (
     id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id                   UUID          NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
     conta_id                  UUID          NOT NULL,
     tipo                      VARCHAR(20)   NOT NULL,
     valor                     NUMERIC(12,2) NOT NULL,   -- com sinal: + entrada, − saída
     data                      DATE          NOT NULL,
     descricao                 VARCHAR(255),
     transferencia_id          UUID,                     -- liga as duas linhas de uma transferência
     incluido_no_saldo_inicial BOOLEAN       NOT NULL DEFAULT false,  -- resposta da pergunta no dia da data_referencia
     criado_em                 TIMESTAMPTZ   NOT NULL DEFAULT now(),

     CONSTRAINT lancamento_conta_fk FOREIGN KEY (conta_id, user_id) REFERENCES conta (id, user_id),
     CONSTRAINT lancamento_tipo_check
         CHECK (tipo IN ('RECEITA', 'DESPESA', 'TRANSFERENCIA', 'SALDO_INICIAL')),
     -- O saldo inicial pode ser positivo, negativo ou zero (conta no cheque especial, por exemplo)
     CONSTRAINT lancamento_sinal_check CHECK (
         (tipo = 'RECEITA'       AND valor > 0) OR
         (tipo = 'DESPESA'       AND valor < 0) OR
         (tipo = 'TRANSFERENCIA' AND valor <> 0) OR
         tipo = 'SALDO_INICIAL'
     ),
     CONSTRAINT lancamento_transferencia_check
         CHECK ((tipo = 'TRANSFERENCIA') = (transferencia_id IS NOT NULL))
);

-- Um SALDO_INICIAL por conta
CREATE UNIQUE INDEX lancamento_saldo_inicial_key ON lancamento (conta_id) WHERE tipo = 'SALDO_INICIAL';

CREATE INDEX lancamento_conta_id_idx      ON lancamento (conta_id);          -- saldo da conta
CREATE INDEX lancamento_user_id_data_idx  ON lancamento (user_id, data);     -- extrato e painel do mês
-- Achar a outra linha da transferência para editar ou apagar as duas juntas
CREATE INDEX lancamento_transferencia_id_idx ON lancamento (transferencia_id) WHERE transferencia_id IS NOT NULL;
