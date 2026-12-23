package br.com.contai.domain.conta.model;

import static br.com.contai.domain.conta.model.NaturezaDaTransferencia.entre;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class NaturezaDaTransferenciaTest {

    @ParameterizedTest
    @EnumSource(value = TipoConta.class, names = "INVESTIMENTO", mode = EnumSource.Mode.EXCLUDE)
    void oSentidoDizSeEInvestimentoOuResgate(TipoConta comum) {
        assertThat(entre(comum, TipoConta.INVESTIMENTO)).isEqualTo(NaturezaDaTransferencia.INVESTIMENTO);
        assertThat(entre(TipoConta.INVESTIMENTO, comum)).isEqualTo(NaturezaDaTransferencia.RESGATE);
    }

    @Test
    void entreContasDoMesmoGrupoNaoHaNatureza() {
        assertThat(entre(TipoConta.INVESTIMENTO, TipoConta.INVESTIMENTO)).isNull();
        assertThat(entre(TipoConta.CORRENTE, TipoConta.POUPANCA)).isNull();
        assertThat(entre(TipoConta.DINHEIRO, TipoConta.CORRENTE)).isNull();
    }
}
