package br.com.contai.application.investimento.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto.Item;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto.Tipo;
import br.com.contai.application.investimento.dto.InvestimentoDto;
import br.com.contai.application.investimento.dto.InvestimentosDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConsultarInvestimentosUseCasesTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CalculadoraDeInvestimentos calculadora =
            new CalculadoraDeInvestimentos(cenario.lancamentos, cenario.valoresInformados);
    private final ListarInvestimentosUseCase listar =
            new ListarInvestimentosUseCase(cenario.contas, calculadora, cenario.usuarioLogado);
    private final DetalharInvestimentoUseCase detalhar =
            new DetalharInvestimentoUseCase(cenario.contas, cenario.lancamentos, calculadora, cenario.usuarioLogado);

    private void informar(UUID produto, String valor, LocalDate data) {
        UUID dono = cenario.usuarioLogado.id();
        cenario.valoresInformados.salvar(
                new ValorInformado(UUID.randomUUID(), dono, produto, new BigDecimal(valor), data, CenarioContas.AGORA));
    }

    private UUID transferir(UUID origem, UUID destino, String valor) {
        return transferir(origem, destino, valor, false, false);
    }

    private UUID transferir(
            UUID origem, UUID destino, String valor, boolean incluidoNaOrigem, boolean incluidoNoDestino) {
        Transferencia t = Transferencia.criar(
                cenario.usuarioLogado.id(),
                origem,
                destino,
                new BigDecimal(valor),
                HOJE,
                "Reserva",
                incluidoNaOrigem,
                incluidoNoDestino,
                HOJE,
                cenario.clock);
        cenario.lancamentos.salvar(t.saida());
        cenario.lancamentos.salvar(t.entrada());
        return t.transferenciaId();
    }

    private void arquivar(UUID contaId) {
        Conta conta = cenario.contas.guardada(contaId).orElseThrow();
        conta.arquivar();
        cenario.contas.salvar(conta);
    }

    @Test
    void listaSoOsInvestimentosAtivosComOTotalDeles() {
        cenario.conta("Nubank", "777.00");
        UUID cdb = cenario.contaDeInvestimento("CDB", "1000.00");
        UUID tesouro = cenario.contaDeInvestimento("Tesouro", "500.00");
        UUID antigo = cenario.contaDeInvestimento("Antigo", "50.00");
        informar(cdb, "1100.00", HOJE);
        arquivar(antigo);

        InvestimentosDto ativos = listar.executar(false);

        assertThat(ativos.produtos()).extracting(InvestimentoDto::id).containsExactly(cdb, tesouro);
        assertThat(ativos.produtos().getFirst().tipo()).isEqualTo("CDB");
        assertThat(ativos.produtos().getFirst().atualizadoEm()).isEqualTo(HOJE);
        assertThat(ativos.produtos().getLast().atualizadoEm()).isNull();
        assertThat(ativos.produtos().getLast().numeros().rendimento()).isNull();
        assertThat(ativos.total().valorAtual()).isEqualByComparingTo("1600.00");
        assertThat(ativos.total().rendimento()).isEqualByComparingTo("100.00");

        InvestimentosDto arquivados = listar.executar(true);
        assertThat(arquivados.produtos()).extracting(InvestimentoDto::id).containsExactly(antigo);
        assertThat(arquivados.produtos().getFirst().arquivado()).isTrue();
        assertThat(arquivados.total().valorAtual()).isEqualByComparingTo("50.00");
    }

    @Test
    void semProdutosOTotalEZeroESemRendimento() {
        InvestimentosDto vazio = listar.executar(false);

        assertThat(vazio.produtos()).isEmpty();
        assertThat(vazio.total().valorAtual()).isZero();
        assertThat(vazio.total().rendimento()).isNull();
    }

    @Test
    void historicoTrazAOutraContaMesmoArquivadaEOValorSemprePositivo() {
        UUID nubank = cenario.conta("Nubank", "5000.00");
        UUID cdb = cenario.contaDeInvestimento("CDB", "1000.00");
        informar(cdb, "1030.00", HOJE.minusDays(1));
        UUID aplicacao = transferir(nubank, cdb, "300.00");
        UUID resgate = transferir(cdb, nubank, "100.00");
        arquivar(nubank);

        DetalheDoInvestimentoDto detalhe = detalhar.executar(cdb);

        assertThat(detalhe.produto().numeros().valorAtual()).isEqualByComparingTo("1230.00");
        assertThat(detalhe.historico()).hasSize(3);
        assertThat(detalhe.historico())
                .filteredOn(i -> i.tipo() != Tipo.VALOR)
                .allSatisfy(i -> {
                    assertThat(i.conta()).isEqualTo(new DetalheDoInvestimentoDto.Conta(nubank, "Nubank", true));
                    assertThat(i.valor()).isPositive();
                    assertThat(i.variacao()).isNull();
                    assertThat(i.descricao()).isEqualTo("Reserva");
                })
                .extracting(Item::tipo, Item::transferenciaId)
                .containsExactlyInAnyOrder(tuple(Tipo.APLICACAO, aplicacao), tuple(Tipo.RESGATE, resgate));
        Item valor = detalhe.historico().getLast();
        assertThat(valor.tipo()).isEqualTo(Tipo.VALOR);
        assertThat(valor.variacao()).isEqualByComparingTo("30.00");
        assertThat(valor.conta()).isNull();
    }

    @Test
    void historicoTrazARespostaGravadaNaLinhaDaContaComum() {
        UUID nubank = cenario.conta("Nubank", "5000.00");
        UUID cdb = cenario.contaDeInvestimento("CDB", "1000.00");
        informar(cdb, "1030.00", HOJE.minusDays(1));
        transferir(nubank, cdb, "300.00", true, false);
        transferir(nubank, cdb, "200.00", false, true);
        transferir(cdb, nubank, "100.00", false, true);

        assertThat(detalhar.executar(cdb).historico())
                .extracting(Item::tipo, i -> i.valor().toPlainString(), Item::incluidoNoSaldoDaConta)
                .containsExactlyInAnyOrder(
                        tuple(Tipo.APLICACAO, "300.00", true),
                        tuple(Tipo.APLICACAO, "200.00", false),
                        tuple(Tipo.RESGATE, "100.00", true),
                        tuple(Tipo.VALOR, "1030.00", null));
    }

    @Test
    void contaComumOuDeOutroUsuarioE404() {
        UUID comum = cenario.conta("Nubank", "10.00");
        UUID cdbDaAna = cenario.contaDeInvestimento("CDB", "10.00");

        assertThatThrownBy(() -> detalhar.executar(comum))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Investimento não encontrado.");

        cenario.entrarComo(cenario.bia);
        assertThatThrownBy(() -> detalhar.executar(cdbDaAna)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(listar.executar(false).produtos()).isEmpty();
    }
}
