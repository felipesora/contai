package br.com.contai.application.conta.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.support.CenarioContas;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListarContasUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ListarContasUseCase listar =
            new ListarContasUseCase(cenario.contas, cenario.lancamentos, cenario.usuarioLogado);

    @Test
    void listaAsContasAtivasDoUsuarioComOSaldoDeCadaUma() {
        cenario.conta("Nubank", "100.00");
        cenario.conta("Inter", "250.50");
        UUID arquivada = cenario.conta("Antiga", "0.00");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(arquivada);
        cenario.entrarComo(cenario.bia);
        cenario.conta("Conta da Bia", "999.00");
        cenario.entrarComo(cenario.ana);

        List<ContaDto> contas = listar.executar(false);

        assertThat(contas).extracting(ContaDto::nome).containsExactly("Inter", "Nubank");
        assertThat(contas.get(0).saldoAtual()).isEqualByComparingTo("250.50");
        assertThat(contas.get(1).saldoAtual()).isEqualByComparingTo("100.00");
    }

    @Test
    void arquivadasTrazSoAsArquivadasDoUsuarioComOSaldo() {
        cenario.conta("Nubank", "100.00");
        UUID antiga = cenario.conta("Antiga", "42.10");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(antiga);
        cenario.entrarComo(cenario.bia);
        UUID daBia = cenario.conta("Arquivada da Bia", "999.00");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(daBia);
        cenario.entrarComo(cenario.ana);

        List<ContaDto> contas = listar.executar(true);

        assertThat(contas).extracting(ContaDto::nome).containsExactly("Antiga");
        assertThat(contas.get(0).saldoAtual()).isEqualByComparingTo("42.10");
        assertThat(contas.get(0).arquivada()).isTrue();
    }

    @Test
    void investimentoNaoEntraEmNenhumaDasDuasListas() {
        cenario.conta("Nubank", "100.00");
        cenario.contaDeInvestimento("CDB", "500.00");
        UUID antigo = cenario.contaDeInvestimento("Tesouro", "0.00");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(antigo);

        assertThat(listar.executar(false)).extracting(ContaDto::nome).containsExactly("Nubank");
        assertThat(listar.executar(true)).isEmpty();
    }

    @Test
    void semContasDevolveListaVazia() {
        assertThat(listar.executar(false)).isEmpty();
        assertThat(listar.executar(true)).isEmpty();
    }
}
