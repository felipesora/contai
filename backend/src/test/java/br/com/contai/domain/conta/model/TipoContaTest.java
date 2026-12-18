package br.com.contai.domain.conta.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TipoContaTest {

    @ParameterizedTest
    @EnumSource(value = TipoConta.class, names = "INVESTIMENTO", mode = EnumSource.Mode.EXCLUDE)
    void aplicacaoDeContaComumEmInvestimentoEInvestimento(TipoConta comum) {
        assertThat(TipoConta.eInvestimento(comum, TipoConta.INVESTIMENTO)).isTrue();
    }

    @Test
    void resgateNaoEInvestimento() {
        assertThat(TipoConta.eInvestimento(TipoConta.INVESTIMENTO, TipoConta.CORRENTE))
                .isFalse();
    }

    @Test
    void entreDuasContasDeInvestimentoNaoEInvestimento() {
        assertThat(TipoConta.eInvestimento(TipoConta.INVESTIMENTO, TipoConta.INVESTIMENTO))
                .isFalse();
    }

    @Test
    void entreDuasContasComunsNaoEInvestimento() {
        assertThat(TipoConta.eInvestimento(TipoConta.CORRENTE, TipoConta.POUPANCA))
                .isFalse();
        assertThat(TipoConta.eInvestimento(TipoConta.DINHEIRO, TipoConta.CORRENTE))
                .isFalse();
    }
}
