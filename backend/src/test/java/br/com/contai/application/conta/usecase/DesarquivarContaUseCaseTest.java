package br.com.contai.application.conta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DesarquivarContaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ArquivarContaUseCase arquivar = new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas);
    private final DesarquivarContaUseCase desarquivar =
            new DesarquivarContaUseCase(cenario.contasDoUsuario, cenario.contas);
    private final ListarContasUseCase listar =
            new ListarContasUseCase(cenario.contas, cenario.lancamentos, cenario.usuarioLogado);

    @Test
    void voltaParaAListaDeAtivasComOMesmoSaldo() {
        UUID conta = cenario.conta("Nubank", "100.00");
        arquivar.executar(conta);

        desarquivar.executar(conta);

        assertThat(listar.executar(true)).isEmpty();
        assertThat(listar.executar(false))
                .singleElement()
                .satisfies(c -> assertThat(c.saldoAtual()).isEqualByComparingTo("100.00"))
                .extracting(ContaDto::arquivada)
                .isEqualTo(false);
    }

    @Test
    void contaAtivaE422() {
        UUID conta = cenario.conta("Nubank", "100.00");

        assertThatThrownBy(() -> desarquivar.executar(conta))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A conta já está ativa.");
    }

    @Test
    void contaDeOutroUsuarioE404EContinuaArquivada() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        arquivar.executar(contaDaBia);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> desarquivar.executar(contaDaBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.contas.guardada(contaDaBia).orElseThrow().isArquivada())
                .isTrue();
    }
}
