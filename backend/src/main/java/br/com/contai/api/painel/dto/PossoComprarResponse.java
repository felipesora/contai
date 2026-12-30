package br.com.contai.api.painel.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.painel.dto.PossoComprarDto;
import br.com.contai.domain.painel.model.ContaDaCompra;
import br.com.contai.domain.painel.model.OpcaoDePagamento;
import br.com.contai.domain.painel.model.OpcaoDePagamento.Impedimento;
import br.com.contai.domain.painel.model.RespostaDaCompra;
import br.com.contai.domain.painel.model.RespostaDaCompra.Aviso;
import br.com.contai.domain.painel.model.RespostaDaCompra.RendimentoParcelando;
import br.com.contai.domain.painel.model.RespostaDaCompra.Situacao;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Só aqui os valores calculados são arredondados, menos os da conta, que já vêm em centavos. Despesas, parcelas e gastos vão positivos, porque a tela os mostra como
 * tamanho; o saldo pode ser negativo. {@code recomendada} é o número de parcelas da opção: 0 é à vista.
 */
public record PossoComprarResponse(
        Situacao situacao,
        Integer recomendada,
        LocalDate contaNegativaEm,
        LocalDate cabeAVistaEm,
        List<Aviso> avisos,
        Rendimento rendimentoParcelando,
        List<Opcao> opcoes,
        Considerado considerado) {

    public record Rendimento(int parcelas, String valor) {

        static Rendimento de(RendimentoParcelando rendimento) {
            return rendimento == null
                    ? null
                    : new Rendimento(rendimento.parcelas(), ValorMonetario.escrever(rendimento.valor()));
        }
    }

    public record Opcao(
            int parcelas,
            String total,
            String valorDaPrimeiraParcela,
            String valorDasDemais,
            String menorSaldo,
            LocalDate dataDoMenorSaldo,
            String sobraPorDia,
            LocalDate sobraAte,
            BigDecimal percentualDaRenda,
            Impedimento impedimento,
            boolean apertada,
            Conta conta) {

        static Opcao de(OpcaoDePagamento opcao) {
            return new Opcao(
                    opcao.parcelas(),
                    ValorMonetario.escrever(opcao.total()),
                    ValorMonetario.escrever(opcao.valorDaPrimeiraParcela()),
                    ValorMonetario.escrever(opcao.valorDasDemais()),
                    arredondar(opcao.menorSaldo().valor()),
                    opcao.menorSaldo().data(),
                    sobra(opcao.sobraPorDia().valor()),
                    opcao.sobraPorDia().ate(),
                    opcao.percentualDaRenda(),
                    opcao.impedimento(),
                    opcao.apertada(),
                    Conta.de(opcao.conta()));
        }

        /** Para baixo: gastar um centavo a mais por dia já poderia deixar a conta negativa. */
        private static String sobra(BigDecimal valor) {
            return ValorMonetario.escrever(valor.max(BigDecimal.ZERO).setScale(2, RoundingMode.DOWN));
        }
    }

    /** Já em centavos, para a conta fechar: ver {@link ContaDaCompra}. O saldo atual está em {@link Considerado}. */
    public record Conta(
            List<Etapa> etapas, LocalDate vencimentoDaPrimeiraParcela, int parcelasAPagar, String faltaPagar) {

        static Conta de(ContaDaCompra conta) {
            return new Conta(
                    conta.etapas().stream().map(Etapa::de).toList(),
                    conta.vencimentoDaPrimeiraParcela(),
                    conta.parcelasAPagar(),
                    ValorMonetario.escrever(conta.faltaPagar()));
        }
    }

    public record Etapa(
            LocalDate ate,
            boolean vesperaDeReceber,
            String receitas,
            String despesas,
            String faturas,
            String compra,
            Integer parcelasPagas,
            String gastoDoDiaADia,
            String sobra) {

        static Etapa de(ContaDaCompra.Etapa etapa) {
            return new Etapa(
                    etapa.ate(),
                    etapa.vesperaDeReceber(),
                    ValorMonetario.escrever(etapa.receitas()),
                    ValorMonetario.escrever(etapa.despesas()),
                    ValorMonetario.escrever(etapa.faturas()),
                    ValorMonetario.escrever(etapa.compra()),
                    etapa.parcelasPagas(),
                    ValorMonetario.escrever(etapa.gastoDoDiaADia()),
                    ValorMonetario.escrever(etapa.sobra()));
        }
    }

    /** {@code mes} é o da primeira fatura em que a compra entraria, como {@code "2027-01"}. */
    public record ParcelasExistentes(String mes, String valor) {

        static ParcelasExistentes de(PossoComprarDto.ParcelasExistentes parcelas) {
            return parcelas == null
                    ? null
                    : new ParcelasExistentes(parcelas.mes().toString(), ValorMonetario.escrever(parcelas.valor()));
        }
    }

    /**
     * {@code parcelasExistentes} é nulo sem cartão. {@code diasConsiderados} é zero quando o gasto do dia a dia não foi
     * calculado.
     */
    public record Considerado(
            String saldoAtual,
            String rendaMensal,
            String despesasFixasMensais,
            ParcelasExistentes parcelasExistentes,
            String limiteDisponivel,
            String gastoDoDiaADiaMensal,
            int diasDeUso,
            int diasConsiderados) {

        static Considerado de(PossoComprarDto.Considerado considerado) {
            boolean temGasto = considerado.gasto() != null;
            return new Considerado(
                    ValorMonetario.escrever(considerado.saldoAtual()),
                    ValorMonetario.escrever(considerado.fixas().renda()),
                    ValorMonetario.escrever(considerado.fixas().despesas()),
                    ParcelasExistentes.de(considerado.parcelasExistentes()),
                    ValorMonetario.escrever(considerado.limiteDisponivel()),
                    temGasto ? ValorMonetario.escrever(considerado.gasto().porMes()) : null,
                    considerado.diasDeUso(),
                    temGasto ? considerado.gasto().dias() : 0);
        }
    }

    public static PossoComprarResponse de(PossoComprarDto dto) {
        RespostaDaCompra resposta = dto.resposta();
        OpcaoDePagamento recomendada = resposta.recomendada();
        return new PossoComprarResponse(
                resposta.situacao(),
                recomendada == null ? null : recomendada.parcelas(),
                resposta.contaNegativaEm(),
                resposta.cabeAVistaEm(),
                resposta.avisos(),
                Rendimento.de(resposta.rendimentoParcelando()),
                resposta.opcoes().stream().map(Opcao::de).toList(),
                Considerado.de(dto.considerado()));
    }

    private static String arredondar(BigDecimal valor) {
        return ValorMonetario.escrever(valor.setScale(2, RoundingMode.HALF_UP));
    }
}
