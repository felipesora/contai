package br.com.contai.domain.painel.model;

import br.com.contai.domain.painel.model.FormaNoCartao.Parcela;
import br.com.contai.domain.painel.model.OpcaoDePagamento.Impedimento;
import br.com.contai.domain.painel.model.ProjecaoDeSaldo.SaldoNoDia;
import br.com.contai.domain.painel.model.ProjecaoDeSaldo.Sobra;
import br.com.contai.domain.painel.model.RespostaDaCompra.Aviso;
import br.com.contai.domain.painel.model.RespostaDaCompra.RendimentoParcelando;
import br.com.contai.domain.painel.model.RespostaDaCompra.Situacao;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * A regra de "Posso comprar?" (ADR 0031): fixa, sem IA, e os mesmos dados dão sempre a mesma resposta. Java puro e sem
 * relógio: tudo vem no {@link PedidoDeCompra}.
 */
public final class AvaliadorDeCompra {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private final PedidoDeCompra pedido;
    private final boolean conheceOGasto;
    private final BigDecimal gastoPorDia;
    private final LocalDate fim;
    private final SortedSet<LocalDate> datasEmComum;

    private AvaliadorDeCompra(PedidoDeCompra pedido) {
        this.pedido = pedido;
        this.conheceOGasto = pedido.diasDeUso() >= LimitesDaCompra.DIAS_PARA_RECOMENDAR;
        this.gastoPorDia = conheceOGasto ? pedido.gasto().porDia() : BigDecimal.ZERO;
        this.fim = fimDoHorizonte(pedido);
        this.datasEmComum = datasEmComum();
    }

    public static RespostaDaCompra avaliar(PedidoDeCompra pedido) {
        return new AvaliadorDeCompra(pedido).responder();
    }

    private RespostaDaCompra responder() {
        if (pedido.rendaMensal().signum() == 0) {
            return new RespostaDaCompra(Situacao.SEM_RENDA, null, null, null, avisos(null), null, List.of());
        }
        List<OpcaoDePagamento> opcoes = opcoes();
        SaldoNoDia semACompra = projetar(pedido.movimentos(), fim).menorSaldo();
        if (semACompra.valor().signum() < 0) {
            return new RespostaDaCompra(
                    Situacao.CONTA_NEGATIVA, null, semACompra.data(), null, avisos(null), null, opcoes);
        }
        OpcaoDePagamento escolhida = escolher(opcoes);
        if (escolhida == null) {
            return new RespostaDaCompra(Situacao.ESPERAR, null, null, cabeAVistaEm(), avisos(null), null, opcoes);
        }
        return new RespostaDaCompra(
                conheceOGasto ? Situacao.RECOMENDA : Situacao.SO_MOSTRA,
                escolhida,
                null,
                null,
                avisos(escolhida),
                rendimentoParcelando(escolhida, opcoes),
                opcoes);
    }

    /** O mesmo para todas as opções: com horizontes diferentes, os menores saldos não seriam comparáveis. */
    private static LocalDate fimDoHorizonte(PedidoDeCompra pedido) {
        return pedido.formasNoCartao().stream()
                .map(FormaNoCartao::ultimoVencimento)
                .reduce(pedido.hoje().plusDays(LimitesDaCompra.DIAS_DE_PROJECAO), AvaliadorDeCompra::maisTarde);
    }

    /**
     * Onde a conta de todas as opções para, para dar para comparar: a véspera do próximo dinheiro a entrar e a véspera do
     * primeiro que entra depois da primeira parcela. Só com a primeira data, 2x e 12x dariam o mesmo resultado, porque
     * nenhuma parcela venceu ainda.
     */
    private SortedSet<LocalDate> datasEmComum() {
        SortedSet<LocalDate> datas = new TreeSet<>();
        LocalDate proxima = vesperaDeReceberDepoisDe(pedido.hoje());
        if (proxima != null) {
            datas.add(proxima);
        }
        if (!pedido.formasNoCartao().isEmpty()) {
            LocalDate vencimento =
                    pedido.formasNoCartao().getFirst().parcelas().getFirst().vencimento();
            LocalDate depois = vesperaDeReceberDepoisDe(vencimento);
            datas.add(depois == null ? vencimento : depois);
        }
        return datas;
    }

    /** Nula se nada entra até o fim do horizonte. */
    private LocalDate vesperaDeReceberDepoisDe(LocalDate dia) {
        return pedido.movimentos().stream()
                .filter(m -> m.tipo() == Movimento.Tipo.RECEITA && m.data().isAfter(dia))
                .map(m -> m.data().minusDays(1))
                .filter(vespera -> !vespera.isAfter(fim))
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    private static LocalDate maisTarde(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private ProjecaoDeSaldo projetar(List<Movimento> movimentos, LocalDate ate) {
        return new ProjecaoDeSaldo(pedido.saldoAtual(), movimentos, gastoPorDia, pedido.hoje(), ate);
    }

    private List<OpcaoDePagamento> opcoes() {
        List<OpcaoDePagamento> opcoes = new ArrayList<>();
        opcoes.add(aVista());
        for (FormaNoCartao forma : pedido.formasNoCartao()) {
            opcoes.add(noCartao(forma));
        }
        return opcoes;
    }

    private OpcaoDePagamento aVista() {
        List<Movimento> movimentos = new ArrayList<>(pedido.movimentos());
        movimentos.add(new Movimento(pedido.hoje(), pedido.valorAVista().negate(), Movimento.Tipo.DESPESA));
        ProjecaoDeSaldo projecao = projetar(movimentos, fim);
        Impedimento impedimento = projecao.menorSaldo().valor().signum() < 0 ? Impedimento.SALDO : null;
        return opcao(null, pedido.valorAVista(), projecao, null, impedimento);
    }

    private OpcaoDePagamento noCartao(FormaNoCartao forma) {
        List<Parcela> parcelas = forma.parcelas();
        ProjecaoDeSaldo projecao = projetar(forma.movimentos(), fim);
        BigDecimal mesMaisPesado = parcelas.stream()
                .map(p -> p.valor().add(pedido.parcelasExistentes().getOrDefault(p.fatura(), BigDecimal.ZERO)))
                .max(Comparator.naturalOrder())
                .orElseThrow();

        Impedimento impedimento = null;
        if (projecao.menorSaldo().valor().signum() < 0) {
            impedimento = Impedimento.SALDO;
        } else if (passaDoPercentual(mesMaisPesado)) {
            impedimento = Impedimento.RENDA;
        } else if (pedido.limiteDisponivel() != null && pedido.valor().compareTo(pedido.limiteDisponivel()) > 0) {
            impedimento = Impedimento.LIMITE;
        }
        return opcao(
                forma,
                pedido.valor(),
                projecao,
                // Para cima: um centavo acima do limite não pode aparecer como 30,0% e estar impedido
                mesMaisPesado.multiply(CEM).divide(pedido.rendaMensal(), 1, RoundingMode.CEILING),
                impedimento);
    }

    /** Multiplica em vez de dividir, para comparar sem arredondar. */
    private boolean passaDoPercentual(BigDecimal parcelas) {
        return parcelas.multiply(CEM)
                        .compareTo(pedido.rendaMensal().multiply(LimitesDaCompra.PERCENTUAL_MAXIMO_DA_RENDA))
                > 0;
    }

    /** @param forma nula à vista */
    private OpcaoDePagamento opcao(
            FormaNoCartao forma,
            BigDecimal total,
            ProjecaoDeSaldo projecao,
            BigDecimal percentualDaRenda,
            Impedimento impedimento) {
        List<Parcela> parcelas = forma == null ? List.of() : forma.parcelas();
        SaldoNoDia menor = projecao.menorSaldo();
        Sobra sobra = projecao.sobraPorDia();
        // O dia mais apertado desta opção pode ser outro, e a conta precisa mostrar de onde ele sai
        SortedSet<LocalDate> datas = new TreeSet<>(datasEmComum);
        datas.add(conheceOGasto || impedimento == Impedimento.SALDO ? menor.data() : sobra.ate());
        BigDecimal folga = gastoPorDia.multiply(BigDecimal.valueOf(LimitesDaCompra.DIAS_DE_FOLGA));
        boolean apertada = impedimento == null && menor.valor().compareTo(folga) < 0;
        return new OpcaoDePagamento(
                parcelas.size(),
                total,
                parcelas.isEmpty() ? null : parcelas.getFirst().valor(),
                parcelas.size() > 1 ? parcelas.getLast().valor() : null,
                menor,
                sobra,
                percentualDaRenda,
                impedimento,
                apertada,
                ContaDaCompra.calcular(pedido, forma, datas, conheceOGasto ? gastoPorDia : null));
    }

    /**
     * À vista se der com folga; senão, o menor número de parcelas. Se todas as que cabem são apertadas, a de maior menor
     * saldo e, no empate, a com menos parcelas.
     */
    private static OpcaoDePagamento escolher(List<OpcaoDePagamento> opcoes) {
        OpcaoDePagamento menosApertada = null;
        for (OpcaoDePagamento opcao : opcoes) {
            if (opcao.cabeComFolga()) {
                return opcao;
            }
            if (opcao.cabe()
                    && (menosApertada == null
                            || opcao.menorSaldo()
                                            .valor()
                                            .compareTo(
                                                    menosApertada.menorSaldo().valor())
                                    > 0)) {
                menosApertada = opcao;
            }
        }
        return menosApertada;
    }

    /** Sem conhecer o gasto do dia a dia, a data seria otimista, e por isso não vem. */
    private LocalDate cabeAVistaEm() {
        if (!conheceOGasto) {
            return null;
        }
        LocalDate hoje = pedido.hoje();
        LocalDate ate = maisTarde(fim, hoje.plusDays(LimitesDaCompra.DIAS_DE_PROJECAO_DA_DATA));
        return projetar(pedido.movimentos(), ate)
                .primeiroDiaQueCabe(pedido.valorAVista(), hoje.plusDays(LimitesDaCompra.DIAS_PROCURANDO_DATA));
    }

    private List<Aviso> avisos(OpcaoDePagamento escolhida) {
        List<Aviso> avisos = new ArrayList<>();
        if (conheceOGasto && pedido.diasDeUso() < LimitesDaCompra.DIAS_DE_HISTORICO) {
            avisos.add(Aviso.POUCO_USO);
        }
        if (conheceOGasto && gastoBaixo()) {
            avisos.add(Aviso.GASTO_BAIXO);
        }
        if (escolhida != null && escolhida.apertada()) {
            avisos.add(Aviso.APERTADO);
        }
        if (pedido.temReceitaAtrasada()) {
            avisos.add(Aviso.RECEITA_ATRASADA);
        }
        return avisos;
    }

    private boolean gastoBaixo() {
        return pedido.gasto()
                        .porMes()
                        .multiply(CEM)
                        .compareTo(pedido.rendaMensal().multiply(LimitesDaCompra.PERCENTUAL_DE_GASTO_BAIXO))
                < 0;
    }

    private RendimentoParcelando rendimentoParcelando(OpcaoDePagamento escolhida, List<OpcaoDePagamento> opcoes) {
        if (escolhida.parcelas() != 0) {
            return null;
        }
        OpcaoDePagamento maisLonga = opcoes.stream()
                .filter(o -> o.parcelas() >= 2 && o.cabeComFolga())
                .max(Comparator.comparingInt(OpcaoDePagamento::parcelas))
                .orElse(null);
        if (maisLonga == null) {
            return null;
        }
        List<Parcela> parcelas =
                pedido.formasNoCartao().get(maisLonga.parcelas() - 1).parcelas();
        BigDecimal valor = pedido.valorAVista().subtract(ValorPresente.de(parcelas, pedido.cdiAnual(), pedido.hoje()));
        if (valor.compareTo(LimitesDaCompra.MENOR_RENDIMENTO) < 0) {
            return null;
        }
        return new RendimentoParcelando(maisLonga.parcelas(), valor.setScale(2, RoundingMode.HALF_UP));
    }
}
