-- Compra parcelada cadastrada em andamento (ADR 0027): quantas parcelas da compra original vieram antes da primeira
-- gravada. valor e parcelas continuam sendo só do que está no app; esta coluna serve para mostrar "7 de 10".
-- As compras que já existem ficam com 0. O DEFAULT também deixa a versão anterior da API continuar gravando.
ALTER TABLE compra
    ADD COLUMN parcelas_anteriores SMALLINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT compra_parcelas_somadas_check
        CHECK (parcelas_anteriores >= 0 AND parcelas + parcelas_anteriores <= 48),
    ADD CONSTRAINT compra_estorno_sem_anteriores_check CHECK (tipo <> 'ESTORNO' OR parcelas_anteriores = 0);
