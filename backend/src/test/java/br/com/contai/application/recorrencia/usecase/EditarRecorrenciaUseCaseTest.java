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
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EditarRecorrenciaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarRecorrenciaUseCase criar = new CriarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias,
            cenario.clock);
    private final EditarRecorrenciaUseCase editar = new EditarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias);

    private UUID nubank;
    private UUID salario;
    private UUID recorrencia;

    @BeforeEach
    void criarSalario() {
        nubank = cenario.conta("Nubank", "100.00");
        salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        recorrencia = criar.executar(
                        "Salário",
                        TipoMovimento.RECEITA,
                        new BigDecimal("4000.00"),
                        nubank,
                        null,
                        salario,
                        Frequencia.ANUAL,
                        12,
                        RegraDeData.diaUtil(5),
                        MES_ATUAL,
                        null)
                .id();
    }

    @Test
    void editaEGuardaOsCamposQueMudam() {
        UUID inter = cenario.conta("Inter", "50.00");

        RecorrenciaDto dto = editar.executar(
                recorrencia, "Salário novo", new BigDecimal("4500.00"), inter, null, null, RegraDeData.ultimoDia());

        assertThat(dto.nome()).isEqualTo("Salário novo");
        assertThat(dto.conta().nome()).isEqualTo("Inter");
        assertThat(dto.categoria()).isNull();
        Recorrencia guardada = cenario.recorrencias.guardada(recorrencia).orElseThrow();
        assertThat(guardada.getValor()).isEqualByComparingTo("4500.00");
        assertThat(guardada.getContaId()).isEqualTo(inter);
        assertThat(guardada.getCategoriaId()).isNull();
        assertThat(guardada.getRegra()).isEqualTo(RegraDeData.ultimoDia());
        // Os campos fixos continuam como foram criados
        assertThat(guardada.getTipo()).isEqualTo(TipoMovimento.RECEITA);
        assertThat(guardada.getFrequencia()).isEqualTo(Frequencia.ANUAL);
        assertThat(guardada.getMesDoAno()).isEqualTo(12);
        assertThat(guardada.getInicio()).isEqualTo(MES_ATUAL);
    }

    @Test
    void editarMantendoContaECategoriaArquivadasFunciona() {
        var conta = cenario.contas.guardada(nubank).orElseThrow();
        conta.arquivar();
        cenario.contas.salvar(conta);
        var categoria = cenario.categorias.guardada(salario).orElseThrow();
        categoria.arquivar();
        cenario.categorias.salvar(categoria);

        RecorrenciaDto dto = editar.executar(
                recorrencia, "Salário", new BigDecimal("4100.00"), nubank, null, salario, RegraDeData.diaUtil(5));

        assertThat(dto.conta()).isEqualTo(new RecorrenciaDto.Conta(nubank, "Nubank", true));
        assertThat(dto.categoria().id()).isEqualTo(salario);
        assertThat(cenario.recorrencias.guardada(recorrencia).orElseThrow().getValor())
                .isEqualByComparingTo("4100.00");
    }

    @Test
    void trocarParaOutraContaArquivadaE422() {
        UUID antiga = cenario.conta("Antiga", "0.00");
        var conta = cenario.contas.guardada(antiga).orElseThrow();
        conta.arquivar();
        cenario.contas.salvar(conta);

        assertThatThrownBy(() -> editar.executar(
                        recorrencia,
                        "Salário",
                        new BigDecimal("4000.00"),
                        antiga,
                        null,
                        salario,
                        RegraDeData.diaUtil(5)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.recorrencias.guardada(recorrencia).orElseThrow().getContaId())
                .isEqualTo(nubank);
    }

    @Test
    void editarEncerradaE422ENaoMudaNada() {
        Recorrencia encerrada = Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                nubank,
                null,
                null,
                "Academia",
                TipoMovimento.DESPESA,
                new BigDecimal("-99.90"),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(10),
                YearMonth.of(2026, 1),
                MES_ATUAL.minusMonths(1),
                Instant.parse("2026-01-01T12:00:00Z"));
        cenario.recorrencias.salvar(encerrada);

        assertThatThrownBy(() -> editar.executar(
                        encerrada.getId(),
                        "Academia nova",
                        new BigDecimal("-120.00"),
                        nubank,
                        null,
                        null,
                        RegraDeData.diaFixo(5)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A recorrência está encerrada e não pode ser editada.");
        Recorrencia guardada = cenario.recorrencias.guardada(encerrada.getId()).orElseThrow();
        assertThat(guardada.getNome()).isEqualTo("Academia");
        assertThat(guardada.getValor()).isEqualByComparingTo("-99.90");
    }

    @Test
    void recorrenciaDeOutroUsuarioE404ENaoMuda() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");

        assertThatThrownBy(() -> editar.executar(
                        recorrencia,
                        "Meu salário",
                        new BigDecimal("1.00"),
                        contaDaBia,
                        null,
                        null,
                        RegraDeData.diaFixo(1)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.recorrencias.guardada(recorrencia).orElseThrow().getNome())
                .isEqualTo("Salário");
    }

    @Test
    void contaOuCategoriaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        UUID categoriaDaBia = cenario.categoria("Bônus", TipoCategoria.RECEITA);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> editar.executar(
                        recorrencia,
                        "Salário",
                        new BigDecimal("4000.00"),
                        contaDaBia,
                        null,
                        null,
                        RegraDeData.diaUtil(5)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> editar.executar(
                        recorrencia,
                        "Salário",
                        new BigDecimal("4000.00"),
                        nubank,
                        null,
                        categoriaDaBia,
                        RegraDeData.diaUtil(5)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    private RecorrenciaDto editarValorNaConta(UUID contaId) {
        return editar.executar(
                recorrencia, "Salário", new BigDecimal("4100.00"), contaId, null, salario, RegraDeData.diaUtil(5));
    }

    @Test
    void trocarParaContaDeInvestimentoE422() {
        UUID cdb = cenario.contaDeInvestimento("CDB", "0.00");

        assertThatThrownBy(() -> editarValorNaConta(cdb))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Conta de investimento não recebe receita nem despesa. Escolha outra conta.");
        assertThat(cenario.recorrencias.guardada(recorrencia).orElseThrow().getContaId())
                .isEqualTo(nubank);
    }

    @Test
    void recorrenciaAntigaEmInvestimentoSoEEditadaTrocandoAConta() {
        UUID inter = cenario.conta("Inter", "0.00");
        cenario.virarInvestimento(nubank);

        assertThatThrownBy(() -> editarValorNaConta(nubank)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.recorrencias.guardada(recorrencia).orElseThrow().getValor())
                .isEqualByComparingTo("4000.00");

        assertThat(editarValorNaConta(inter).conta().id()).isEqualTo(inter);
    }
}
