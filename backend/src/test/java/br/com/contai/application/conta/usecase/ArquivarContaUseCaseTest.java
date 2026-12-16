package br.com.contai.application.conta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArquivarContaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ArquivarContaUseCase arquivar = new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas);

    @Test
    void arquivaEMantemOsLancamentos() {
        UUID conta = cenario.conta("Nubank", "100.00");

        arquivar.executar(conta);

        assertThat(cenario.contas.guardada(conta).orElseThrow().isArquivada()).isTrue();
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> arquivar.executar(contaDaBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.contas.guardada(contaDaBia).orElseThrow().isArquivada())
                .isFalse();
    }
}
