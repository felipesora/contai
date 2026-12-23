package br.com.contai.application.recorrencia.usecase;

import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CriarRecorrenciaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarRecorrenciaUseCase criar = new CriarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias,
            cenario.clock);

    @Test
    void criaSalarioNoQuintoDiaUtilEGuarda() {
        UUID nubank = cenario.conta("Nubank", "100.00");
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);

        RecorrenciaDto dto = criar.executar(
                "Salário",
                TipoMovimento.RECEITA,
                new BigDecimal("4000.00"),
                nubank,
                null,
                salario,
                Frequencia.MENSAL,
                null,
                RegraDeData.diaUtil(5),
                YearMonth.of(2027, 1),
                null);

        assertThat(dto.nome()).isEqualTo("Salário");
        assertThat(dto.conta()).isEqualTo(new RecorrenciaDto.Conta(nubank, "Nubank", false));
        assertThat(dto.categoria()).isEqualTo(new RecorrenciaDto.Categoria(salario, "Salário"));
        assertThat(dto.regra()).isEqualTo(RegraDeData.diaUtil(5));
        assertThat(dto.encerrada()).isFalse();
        Recorrencia guardada = cenario.recorrencias.guardada(dto.id()).orElseThrow();
        assertThat(guardada.getUserId()).isEqualTo(cenario.ana);
        assertThat(guardada.getValor()).isEqualByComparingTo("4000.00");
        assertThat(guardada.getInicio()).isEqualTo(YearMonth.of(2027, 1));
    }

    @Test
    void criaIpvaAnualSemCategoriaComInicioNoMesAtual() {
        UUID nubank = cenario.conta("Nubank", "100.00");

        RecorrenciaDto dto = criar.executar(
                "IPVA",
                TipoMovimento.DESPESA,
                new BigDecimal("-1800.00"),
                nubank,
                null,
                null,
                Frequencia.ANUAL,
                3,
                RegraDeData.diaFixo(20),
                MES_ATUAL,
                null);

        assertThat(dto.frequencia()).isEqualTo(Frequencia.ANUAL);
        assertThat(dto.mesDoAno()).isEqualTo(3);
        assertThat(dto.categoria()).isNull();
        assertThat(dto.inicio()).isEqualTo(MES_ATUAL);
    }

    @Test
    void recusaInicioNoMesPassadoENaoGuarda() {
        UUID nubank = cenario.conta("Nubank", "100.00");

        assertThatThrownBy(() -> criarSalario(nubank, null, MES_ATUAL.minusMonths(1)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.recorrencias.listarNaoEncerradas(cenario.ana, MES_ATUAL))
                .isEmpty();
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> criarSalario(contaDaBia, null, MES_ATUAL))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void categoriaDeOutroUsuarioE404() {
        UUID nubank = cenario.conta("Nubank", "100.00");
        cenario.entrarComo(cenario.bia);
        UUID salarioDaBia = cenario.categoria("Salário", TipoCategoria.RECEITA);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> criarSalario(nubank, salarioDaBia, MES_ATUAL))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void contaArquivadaE422() {
        UUID nubank = cenario.conta("Nubank", "100.00");
        arquivarConta(nubank);

        assertThatThrownBy(() -> criarSalario(nubank, null, MES_ATUAL)).isInstanceOf(RegraDeNegocioException.class);
    }

    private RecorrenciaDto criarSalario(UUID contaId, UUID categoriaId, YearMonth inicio) {
        return criar.executar(
                "Salário",
                TipoMovimento.RECEITA,
                new BigDecimal("4000.00"),
                contaId,
                null,
                categoriaId,
                Frequencia.MENSAL,
                null,
                RegraDeData.diaUtil(5),
                inicio,
                null);
    }

    private void arquivarConta(UUID contaId) {
        var conta = cenario.contas.guardada(contaId).orElseThrow();
        conta.arquivar();
        cenario.contas.salvar(conta);
    }

    @Test
    void contaDeInvestimentoE422ENaoGuarda() {
        UUID cdb = cenario.contaDeInvestimento("CDB", "100.00");

        assertThatThrownBy(() -> criarSalario(cdb, null, MES_ATUAL))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Conta de investimento não recebe receita nem despesa. Escolha outra conta.");
        assertThat(cenario.recorrencias.listarNaoEncerradas(cenario.ana, MES_ATUAL))
                .isEmpty();
    }
}
