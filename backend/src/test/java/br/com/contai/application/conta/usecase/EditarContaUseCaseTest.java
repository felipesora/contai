package br.com.contai.application.conta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EditarContaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final EditarContaUseCase editar = new EditarContaUseCase(cenario.contasDoUsuario, cenario.contas);

    @Test
    void trocaONomeEDevolveOSaldo() {
        UUID conta = cenario.conta("Nubank", "250.00");

        ContaDto editada = editar.executar(conta, "Nubank PJ", "Nubank", null);

        assertThat(editada.nome()).isEqualTo("Nubank PJ");
        assertThat(editada.saldoAtual()).isEqualByComparingTo("250.00");
        assertThat(cenario.contas.guardada(conta).orElseThrow().getNome()).isEqualTo("Nubank PJ");
    }

    @Test
    void contaDeOutroUsuarioE404() {
        UUID contaDaBia = contaDaBia();

        assertThatThrownBy(() -> editar.executar(contaDaBia, "Minha", null, null))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.contas.guardada(contaDaBia).orElseThrow().getNome()).isEqualTo("Inter");
    }

    private UUID contaDaBia() {
        cenario.entrarComo(cenario.bia);
        UUID conta = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);
        return conta;
    }
}
