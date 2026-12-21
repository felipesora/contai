package br.com.contai.domain.painel.model;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.painel.model.Vencimento.Acao;
import br.com.contai.domain.painel.model.Vencimento.Tipo;
import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * O que a pessoa precisa pagar ou receber agora (ADR 0028): os atrasados, sem limite de tempo, e o que vence de hoje
 * até daqui a {@value #DIAS} dias, os dois dias inclusive. Não depende do mês escolhido na tela.
 *
 * <p>A recorrência de cartão aparece em linha própria, pela data dela, e o valor da fatura é só o das compras: é o que
 * o pagamento precisa bater. No saldo previsto é diferente, porque lá ela não tem linha e entra no total da fatura.
 */
public final class ProximosVencimentos {

    public static final int DIAS = 30;

    // Os atrasados têm data antes de hoje, então ordenar por data já os põe primeiro, do mais antigo ao mais novo
    private static final Comparator<Vencimento> ORDEM = Comparator.comparing(Vencimento::data)
            .thenComparing(Vencimento::tipo)
            .thenComparing(Vencimento::nome, String.CASE_INSENSITIVE_ORDER);

    private ProximosVencimentos() {}

    /** O último dia que entra. */
    public static LocalDate limite(LocalDate hoje) {
        return hoje.plusDays(DIAS);
    }

    /**
     * @param compromissos os pendentes até {@link #limite(LocalDate)}
     * @param cartoes os das faturas, pelo id, para o nome e a conta que paga
     */
    public static List<Vencimento> de(Compromissos compromissos, Map<UUID, Cartao> cartoes, LocalDate hoje) {
        List<Vencimento> vencimentos = new ArrayList<>();
        Stream.concat(compromissos.recorrenciasNaConta().stream(), compromissos.recorrenciasNoCartao().stream())
                .map(previsto -> daRecorrencia(previsto, hoje))
                .forEach(vencimentos::add);
        for (FaturaAPagar aPagar : compromissos.faturas()) {
            Fatura fatura = aPagar.fatura();
            // Total zero ou a favor da pessoa não tem o que pagar, aberta ou fechada
            if (fatura.total().signum() >= 0) {
                continue;
            }
            vencimentos.add(daFatura(aPagar, cartoes.get(aPagar.cartaoId()), hoje));
        }
        vencimentos.sort(ORDEM);
        return List.copyOf(vencimentos);
    }

    private static Vencimento daRecorrencia(Previsto previsto, LocalDate hoje) {
        return new Vencimento(
                Tipo.RECORRENCIA,
                previsto.data(),
                previsto.data().isBefore(hoje),
                previsto.nome(),
                previsto.tipo(),
                previsto.valor(),
                previsto.contaId(),
                previsto.cartaoId(),
                previsto.categoriaId(),
                previsto.recorrenciaId(),
                previsto.mesReferencia(),
                // A confirmação aceita a ocorrência antes do dia previsto, com o lançamento em data até hoje
                Acao.CONFIRMAR,
                previsto.dataDaRegra());
    }

    private static Vencimento daFatura(FaturaAPagar aPagar, Cartao cartao, LocalDate hoje) {
        Fatura fatura = aPagar.fatura();
        return new Vencimento(
                Tipo.FATURA,
                aPagar.vencimento(),
                aPagar.vencimento().isBefore(hoje),
                "Fatura " + cartao.getNome(),
                TipoMovimento.DESPESA,
                aPagar.totalDasCompras(),
                cartao.getContaId(),
                cartao.getId(),
                null,
                null,
                fatura.mesReferencia(),
                fatura.isAPagar() ? Acao.PAGAR : null,
                null);
    }
}
