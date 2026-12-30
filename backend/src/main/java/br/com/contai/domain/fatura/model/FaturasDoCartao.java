package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.DatasDaFatura;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * As faturas de um cartão e as regras entre elas (ADR 0027): em qual uma compra pode entrar, e até onde uma data pode
 * ser ajustada. Nenhuma compra entra numa fatura paga nem sai dela, e nenhuma cai antes da primeira fatura do cartão.
 *
 * <p>O que sobra a favor da pessoa numa fatura abate a seguinte, e por isso o total de uma depende das anteriores. Os
 * métodos que recebem {@code compras} precisam de todas as do cartão.
 */
public record FaturasDoCartao(YearMonth primeira, CicloDoCartao ciclo, Set<YearMonth> pagas) {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    public static FaturasDoCartao de(Cartao cartao, List<FaturaGravada> gravadas) {
        Map<YearMonth, AjusteDeDatas> ajustes = new HashMap<>();
        Set<YearMonth> pagas = new HashSet<>();
        for (FaturaGravada gravada : gravadas) {
            ajustes.put(gravada.mesReferencia(), gravada.ajuste());
            if (gravada.isPaga()) {
                pagas.add(gravada.mesReferencia());
            }
        }
        CicloDoCartao ciclo = new CicloDoCartao(cartao.getRegras(), ajustes);
        return new FaturasDoCartao(cartao.getPrimeiraFatura(), ciclo, Set.copyOf(pagas));
    }

    /** Da primeira até a última com parcelas, e pelo menos até a atual. */
    public List<Fatura> calcular(List<Compra> compras, LocalDate hoje) {
        YearMonth ultima = atual(hoje);
        for (Compra compra : compras) {
            if (compra.getUltimaFatura().isAfter(ultima)) {
                ultima = compra.getUltimaFatura();
            }
        }
        return calcularAte(ultima, compras, hoje);
    }

    /** Da primeira até a {@code ultima}, inclusive. */
    public List<Fatura> calcularAte(YearMonth ultima, List<Compra> compras, LocalDate hoje) {
        NavigableMap<YearMonth, BigDecimal> totais = totais(compras);
        Map<YearMonth, YearMonth> quitadas = quitadas(compras);
        List<Fatura> faturas = new ArrayList<>();
        for (YearMonth mes = primeira; !mes.isAfter(ultima); mes = mes.plusMonths(1)) {
            faturas.add(calcular(mes, compras, totais, quitadas, hoje));
        }
        return faturas;
    }

    /**
     * O limite menos o que ainda não foi pago, inclusive as parcelas futuras. Nulo sem limite, e negativo se as compras
     * passaram dele.
     *
     * @param faturas as de {@link #calcular(List, LocalDate)}, até a última com parcelas
     */
    public static BigDecimal limiteDisponivel(BigDecimal limite, List<Fatura> faturas) {
        if (limite == null) {
            return null;
        }
        BigDecimal disponivel = limite;
        for (Fatura fatura : faturas) {
            if (fatura.isDevida()) {
                disponivel = disponivel.add(fatura.total()); // o que a pessoa deve é negativo
            }
        }
        // O crédito de cada fatura já está no total da seguinte: por aqui, só falta o que sobrou na última
        return disponivel.add(faturas.getLast().creditoParaAProxima());
    }

    /** As compras parceladas com alguma parcela que ainda falta pagar, sem ordem definida. Estorno não entra. */
    public List<ParceladaEmAndamento> parceladas(List<Compra> compras, LocalDate hoje) {
        Map<UUID, List<ItemDaFatura>> restantes = calcular(compras, hoje).stream()
                .filter(Fatura::faltaPagar)
                .flatMap(fatura -> fatura.itens().stream())
                .collect(Collectors.groupingBy(item -> item.compra().getId()));
        return compras.stream()
                .filter(compra -> compra.isParcelada() && restantes.containsKey(compra.getId()))
                .map(compra -> new ParceladaEmAndamento(compra, restantes.get(compra.getId())))
                .toList();
    }

    public Fatura calcular(YearMonth mes, List<Compra> compras, LocalDate hoje) {
        return calcular(mes, compras, totais(compras), quitadas(compras), hoje);
    }

    private Fatura calcular(
            YearMonth mes,
            List<Compra> compras,
            NavigableMap<YearMonth, BigDecimal> totais,
            Map<YearMonth, YearMonth> quitadas,
            LocalDate hoje) {
        BigDecimal credito = creditoPara(mes, totais);
        return Fatura.calcular(ciclo, mes, compras, credito, pagas.contains(mes), quitadas.get(mes), hoje);
    }

    /**
     * O total de cada fatura, já com o crédito da anterior. Vai só até a última com parcela ou paga: dali em diante
     * nada mais entra, e o crédito que sobrou é o mesmo para qualquer mês, por mais longe que esteja.
     */
    private NavigableMap<YearMonth, BigDecimal> totais(List<Compra> compras) {
        TreeMap<YearMonth, BigDecimal> somas = new TreeMap<>();
        for (Compra compra : compras) {
            for (int parcela = 1; parcela <= compra.getParcelas(); parcela++) {
                YearMonth mes = compra.getPrimeiraFatura().plusMonths(parcela - 1L);
                somas.merge(mes, compra.valorDaParcela(parcela), BigDecimal::add);
            }
        }
        pagas.forEach(paga -> somas.putIfAbsent(paga, ZERO));

        TreeMap<YearMonth, BigDecimal> totais = new TreeMap<>();
        if (somas.isEmpty()) {
            return totais;
        }
        for (YearMonth mes = primeira; !mes.isAfter(somas.lastKey()); mes = mes.plusMonths(1)) {
            BigDecimal daFatura = somas.getOrDefault(mes, ZERO);
            totais.put(mes, creditoPara(mes, totais).add(daFatura));
        }
        return totais;
    }

    /** O que a fatura anterior deixa para a do mês. A paga não deixa nada: ela foi paga pelo total. */
    private BigDecimal creditoPara(YearMonth mes, NavigableMap<YearMonth, BigDecimal> totais) {
        Map.Entry<YearMonth, BigDecimal> anterior = totais.lowerEntry(mes);
        if (anterior == null || pagas.contains(anterior.getKey())) {
            return ZERO;
        }
        return Fatura.creditoDe(anterior.getValue());
    }

    /**
     * As faturas que não tiveram cobrança e foram quitadas junto com uma paga: as que vêm logo antes dela, até a última
     * paga ou uma que ainda deve. O crédito delas já foi usado, e a soma dos itens delas com os da paga é o valor do
     * pagamento. Por isso também não mudam mais. A que não teve nenhum movimento fica de fora, e continua aceitando
     * compras.
     *
     * @return o mês de cada uma e o da paga
     */
    public Map<YearMonth, YearMonth> quitadas(List<Compra> compras) {
        NavigableMap<YearMonth, BigDecimal> totais = totais(compras);
        Map<YearMonth, YearMonth> quitadas = new HashMap<>();
        for (YearMonth paga : pagas) {
            YearMonth mes = paga.minusMonths(1);
            while (!mes.isBefore(primeira)
                    && !pagas.contains(mes)
                    && totais.get(mes).signum() >= 0) {
                YearMonth daVez = mes;
                boolean temItens = compras.stream().anyMatch(compra -> compra.temParcelaEm(daVez));
                if (temItens || creditoPara(mes, totais).signum() > 0) {
                    quitadas.put(mes, paga);
                }
                mes = mes.minusMonths(1);
            }
        }
        return quitadas;
    }

    /** A aberta, ou a primeira do cartão se uma mudança nas datas deixou a aberta antes dela. */
    public YearMonth atual(LocalDate hoje) {
        YearMonth aberta = ciclo.faturaDe(hoje);
        return aberta.isBefore(primeira) ? primeira : aberta;
    }

    /** As que não aceitam mais compras: as pagas e as quitadas junto com uma paga. */
    public Set<YearMonth> naoMudam(List<Compra> compras) {
        Set<YearMonth> naoMudam = new HashSet<>(pagas);
        naoMudam.addAll(quitadas(compras).keySet());
        return naoMudam;
    }

    /** A atual ou, se ela não aceita mais compras, a primeira seguinte que aceita. */
    public YearMonth primeiraQueAceita(Set<YearMonth> naoMudam, LocalDate hoje) {
        YearMonth mes = atual(hoje);
        while (naoMudam.contains(mes)) {
            mes = mes.plusMonths(1);
        }
        return mes;
    }

    /** Como ficariam com o ajuste, que precisa manter os fechamentos em ordem e não fechar depois de vencer. */
    public FaturasDoCartao comAjuste(YearMonth mes, AjusteDeDatas ajuste, List<Compra> compras) {
        if (pagas.contains(mes)) {
            throw new RegraDeNegocioException(
                    "A fatura de " + formatar(mes) + " já foi paga, e as datas dela não mudam.");
        }
        exigirNaoQuitada(mes, compras);
        Map<YearMonth, AjusteDeDatas> ajustes = new HashMap<>(ciclo.ajustes());
        ajustes.put(mes, ajuste);
        CicloDoCartao novo = new CicloDoCartao(ciclo.regras(), ajustes);
        if (!fechaEntreAsVizinhas(novo, mes)) {
            LocalDate anterior = novo.datasDe(mes.minusMonths(1)).fechamento();
            LocalDate seguinte = novo.datasDe(mes.plusMonths(1)).fechamento();
            throw new RegraDeNegocioException("O fechamento deve ficar depois de " + formatar(anterior) + " e antes de "
                    + formatar(seguinte) + ", os das faturas vizinhas.");
        }
        if (fechaDepoisDeVencer(novo, mes)) {
            throw new RegraDeNegocioException("O fechamento não pode ser depois do vencimento.");
        }
        return new FaturasDoCartao(primeira, novo, pagas);
    }

    /**
     * Os meses com ajuste que não serve mais depois que as datas do cartão mudam, porque tiraria os fechamentos de
     * ordem ou fecharia depois de vencer. Tirar um ajuste pode mudar o vizinho, então confere de novo até não sobrar
     * nenhum.
     */
    public Set<YearMonth> ajustesQueNaoCabem() {
        Map<YearMonth, AjusteDeDatas> restantes = new TreeMap<>(ciclo.ajustes());
        Set<YearMonth> naoCabem = new HashSet<>();
        boolean mudou = true;
        while (mudou) {
            mudou = false;
            for (YearMonth mes : List.copyOf(restantes.keySet())) {
                CicloDoCartao atual = new CicloDoCartao(ciclo.regras(), restantes);
                boolean temAjuste = !restantes.get(mes).equals(AjusteDeDatas.NENHUM);
                if (temAjuste && (!fechaEntreAsVizinhas(atual, mes) || fechaDepoisDeVencer(atual, mes))) {
                    restantes.remove(mes);
                    naoCabem.add(mes);
                    mudou = true;
                }
            }
        }
        return naoCabem;
    }

    private static boolean fechaEntreAsVizinhas(CicloDoCartao ciclo, YearMonth mes) {
        LocalDate fechamento = ciclo.datasDe(mes).fechamento();
        LocalDate anterior = ciclo.datasDe(mes.minusMonths(1)).fechamento();
        LocalDate seguinte = ciclo.datasDe(mes.plusMonths(1)).fechamento();
        return fechamento.isAfter(anterior) && fechamento.isBefore(seguinte);
    }

    private static boolean fechaDepoisDeVencer(CicloDoCartao ciclo, YearMonth mes) {
        DatasDaFatura datas = ciclo.datasDe(mes);
        return datas.fechamento().isAfter(datas.vencimento());
    }

    /**
     * A fatura que a pessoa escolheu, que precisa ser a da data, a anterior ou a seguinte.
     *
     * @param atual a fatura em que a compra já está, aceita mesmo longe da data: os valores iniciais e uma mudança nas
     *     datas do cartão podem deixá-la assim. Nula numa compra nova ou quando a data muda
     */
    public YearMonth escolher(LocalDate data, YearMonth escolhida, YearMonth atual) {
        YearMonth daData = ciclo.faturaDe(data);
        boolean vizinha = !escolhida.isBefore(daData.minusMonths(1)) && !escolhida.isAfter(daData.plusMonths(1));
        if (!vizinha && !escolhida.equals(atual)) {
            throw new RegraDeNegocioException("Pela data, a compra é da fatura de " + formatar(daData)
                    + ". Escolha essa, a anterior ou a seguinte.");
        }
        return escolhida;
    }

    /** A da data, a anterior e a seguinte, sem as que não mudam mais e sem as anteriores à primeira do cartão. */
    public List<YearMonth> opcoes(LocalDate data, List<Compra> compras) {
        YearMonth daData = ciclo.faturaDe(data);
        Map<YearMonth, YearMonth> quitadas = quitadas(compras);
        List<YearMonth> opcoes = new ArrayList<>();
        for (YearMonth mes : List.of(daData.minusMonths(1), daData, daData.plusMonths(1))) {
            if (!mes.isBefore(primeira) && !pagas.contains(mes) && !quitadas.containsKey(mes)) {
                opcoes.add(mes);
            }
        }
        return opcoes;
    }

    /** Antes de mudar, para a compra não sair de uma fatura que não muda mais. */
    public void exigirQuePodeMudar(Compra compra, List<Compra> compras) {
        for (YearMonth mes : meses(compra)) {
            if (pagas.contains(mes)) {
                throw new RegraDeNegocioException("A fatura de " + formatar(mes)
                        + " já foi paga, e as compras dela não mudam. Para corrigir, lance um estorno.");
            }
            exigirNaoQuitada(mes, compras);
        }
    }

    /**
     * Para uma compra nova ou já mudada.
     *
     * @param compras as do cartão antes da mudança, com a versão antiga da compra se ela já existia
     */
    public void exigirQueAceita(Compra compra, List<Compra> compras) {
        exigirDepoisDaPrimeira(compra);
        exigirQuePodeMudar(compra, compras);
        List<Compra> depois = sem(compra, compras);
        depois.add(compra);
        exigirPagasIguais(compras, depois);
    }

    public void exigirQuePodeExcluir(Compra compra, List<Compra> compras) {
        exigirQuePodeMudar(compra, compras);
        exigirPagasIguais(compras, sem(compra, compras));
    }

    private void exigirNaoQuitada(YearMonth mes, List<Compra> compras) {
        YearMonth paga = quitadas(compras).get(mes);
        if (paga == null) {
            return;
        }
        String motivo = totais(compras).get(mes).signum() > 0
                ? "O crédito da fatura de " + formatar(mes) + " já foi usado na de "
                : "A fatura de " + formatar(mes) + " foi quitada junto com a de ";
        throw new RegraDeNegocioException(
                motivo + formatar(paga) + ", que está paga. Para corrigir, exclua o pagamento.");
    }

    /**
     * Uma fatura que ainda deve, antes de uma paga, continua aceitando mudanças. Mas um estorno maior que a dívida, ou a
     * exclusão de uma compra, deixaria nela um crédito, que mudaria o total da paga.
     */
    private void exigirPagasIguais(List<Compra> antes, List<Compra> depois) {
        YearMonth mudou = pagaQueMudaria(totais(antes), totais(depois));
        if (mudou != null) {
            throw new RegraDeNegocioException("A fatura de " + formatar(mudou.minusMonths(1))
                    + " ficaria com crédito, que abateria a de " + formatar(mudou)
                    + ", já paga. Para continuar, exclua o pagamento dela.");
        }
    }

    /** A primeira paga com o total diferente, ou nulo se nenhuma muda. */
    private YearMonth pagaQueMudaria(Map<YearMonth, BigDecimal> antes, Map<YearMonth, BigDecimal> depois) {
        return pagas.stream()
                .filter(paga -> antes.get(paga).compareTo(depois.get(paga)) != 0)
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    private static List<Compra> sem(Compra compra, List<Compra> compras) {
        List<Compra> outras = new ArrayList<>(compras);
        outras.removeIf(outra -> outra.getId().equals(compra.getId()));
        return outras;
    }

    private void exigirDepoisDaPrimeira(Compra compra) {
        if (compra.getPrimeiraFatura().isBefore(primeira)) {
            throw new RegraDeNegocioException("A compra cairia na fatura de " + formatar(compra.getPrimeiraFatura())
                    + ", e as faturas deste cartão começam em " + formatar(primeira) + ".");
        }
    }

    /**
     * Depois que as datas mudam, passa para a fatura certa as compras que o app colocou. Ficam onde estão as que a
     * pessoa escolheu, as que sairiam de uma fatura que não muda mais ou entrariam em uma, as que mudariam o total de
     * uma paga pelo crédito e as que cairiam antes da primeira.
     *
     * @return só as que mudaram, para gravar
     */
    public List<Compra> recalcular(List<Compra> compras) {
        List<Compra> mudadas = new ArrayList<>();
        for (Compra compra : compras) {
            YearMonth antiga = compra.getPrimeiraFatura();
            YearMonth nova = ciclo.faturaDe(compra.getData());
            if (compra.isFaturaEscolhida() || nova.equals(antiga) || nova.isBefore(primeira)) {
                continue;
            }
            Set<YearMonth> naoMudam = naoMudam(compras);
            if (temAlguma(naoMudam, meses(compra)) || temAlguma(naoMudam, meses(nova, compra.getParcelas()))) {
                continue;
            }
            Map<YearMonth, BigDecimal> antes = totais(compras);
            compra.recalcularFatura(nova);
            if (pagaQueMudaria(antes, totais(compras)) != null) {
                compra.recalcularFatura(antiga);
                continue;
            }
            mudadas.add(compra);
        }
        return mudadas;
    }

    private static boolean temAlguma(Set<YearMonth> procuradas, List<YearMonth> meses) {
        return meses.stream().anyMatch(procuradas::contains);
    }

    private static List<YearMonth> meses(Compra compra) {
        return meses(compra.getPrimeiraFatura(), compra.getParcelas());
    }

    private static List<YearMonth> meses(YearMonth primeira, int parcelas) {
        List<YearMonth> meses = new ArrayList<>();
        for (int i = 0; i < parcelas; i++) {
            meses.add(primeira.plusMonths(i));
        }
        return meses;
    }

    private static String formatar(LocalDate data) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy").format(data);
    }

    private static String formatar(YearMonth mes) {
        return "%02d/%d".formatted(mes.getMonthValue(), mes.getYear());
    }
}
