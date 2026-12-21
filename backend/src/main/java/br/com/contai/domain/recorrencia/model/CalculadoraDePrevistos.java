package br.com.contai.domain.recorrencia.model;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.lancamento.model.Lancamento;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Monta os previstos na hora, sem gravar nada (ADR 0026), a partir das recorrências, das linhas de ocorrência e dos
 * lançamentos e compras do mês pedido. Java puro e sem relógio: {@code hoje} vem de quem chama.
 */
public final class CalculadoraDePrevistos {

    private static final Comparator<Previsto> POR_DATA =
            Comparator.comparing(Previsto::data).thenComparing(Previsto::nome).thenComparing(Previsto::mesReferencia);

    private CalculadoraDePrevistos() {}

    /**
     * @param recorrencias todas as do usuário, inclusive as encerradas, que podem ter atrasados e confirmados
     * @param ocorrencias todas as linhas de ocorrência do usuário
     * @param lancamentosDoMes os lançamentos com data no mês pedido: os confirmados contam no mês do lançamento
     * @param comprasDoMes as compras no cartão com data no mês pedido, pelo mesmo motivo
     */
    public static Previstos calcular(
            List<Recorrencia> recorrencias,
            List<Ocorrencia> ocorrencias,
            List<Lancamento> lancamentosDoMes,
            List<Compra> comprasDoMes,
            YearMonth mes,
            LocalDate hoje) {
        Map<Chave, Ocorrencia> porMes = porMes(ocorrencias);

        List<Previsto> atrasados = new ArrayList<>();
        List<Previsto> doMes = new ArrayList<>();
        for (Recorrencia recorrencia : recorrencias) {
            atrasados.addAll(atrasadosDe(recorrencia, porMes, hoje));
            doMes.addAll(pendentesEPuladosNoMes(recorrencia, porMes, mes, hoje));
        }
        doMes.addAll(confirmadosNoMes(recorrencias, ocorrencias, lancamentosDoMes, mes));
        doMes.addAll(confirmadosNoCartao(recorrencias, ocorrencias, comprasDoMes, mes));

        atrasados.sort(POR_DATA);
        doMes.sort(POR_DATA);
        return new Previstos(List.copyOf(atrasados), List.copyOf(doMes));
    }

    /**
     * Tudo que ainda não foi confirmado nem pulado, com data de qualquer dia até {@code limite}, inclusive: atrasados
     * e previstos, de conta e de cartão, numa lista só e por data. Cada ocorrência aparece uma vez, qualquer que seja
     * o limite, ao contrário de somar {@link #calcular} mês a mês, que repete os atrasados em todo mês.
     *
     * @param recorrencias todas as do usuário, inclusive as encerradas, que podem ter atrasados
     * @param ocorrencias todas as linhas de ocorrência do usuário
     */
    public static List<Previsto> pendentesAte(
            List<Recorrencia> recorrencias, List<Ocorrencia> ocorrencias, LocalDate limite, LocalDate hoje) {
        Map<Chave, Ocorrencia> porMes = porMes(ocorrencias);
        // A data pode cair até um mês antes do mês de referência: o salário de fevereiro pode vir em 29/01
        YearMonth ultimaReferencia = YearMonth.from(limite).plusMonths(1);
        List<Previsto> pendentes = new ArrayList<>();
        for (Recorrencia recorrencia : recorrencias) {
            YearMonth ultima = ultimaReferencia;
            if (recorrencia.getFim() != null && recorrencia.getFim().isBefore(ultima)) {
                ultima = recorrencia.getFim();
            }
            for (YearMonth ref = recorrencia.getInicio(); !ref.isAfter(ultima); ref = ref.plusMonths(1)) {
                Previsto previsto = naoConfirmado(recorrencia, ref, porMes, hoje);
                if (previsto != null
                        && previsto.situacao() != SituacaoPrevisto.PULADO
                        && !previsto.data().isAfter(limite)) {
                    pendentes.add(previsto);
                }
            }
        }
        pendentes.sort(POR_DATA);
        return List.copyOf(pendentes);
    }

    private static Map<Chave, Ocorrencia> porMes(List<Ocorrencia> ocorrencias) {
        return ocorrencias.stream()
                .collect(Collectors.toMap(
                        o -> new Chave(o.getRecorrenciaId(), o.getMesReferencia()), Function.identity()));
    }

    /**
     * Do início até o mês seguinte ao de hoje: uma receita de março pode ser antecipada para fevereiro, e um ajuste
     * leva a data até um mês antes. Depois disso nenhuma data passou ainda.
     */
    private static List<Previsto> atrasadosDe(Recorrencia recorrencia, Map<Chave, Ocorrencia> porMes, LocalDate hoje) {
        YearMonth ultimo = YearMonth.from(hoje).plusMonths(1);
        if (recorrencia.getFim() != null && recorrencia.getFim().isBefore(ultimo)) {
            ultimo = recorrencia.getFim();
        }
        List<Previsto> atrasados = new ArrayList<>();
        for (YearMonth ref = recorrencia.getInicio(); !ref.isAfter(ultimo); ref = ref.plusMonths(1)) {
            Previsto previsto = naoConfirmado(recorrencia, ref, porMes, hoje);
            if (previsto != null && previsto.situacao() == SituacaoPrevisto.ATRASADO) {
                atrasados.add(previsto);
            }
        }
        return atrasados;
    }

    /**
     * A data pode cair fora do mês de referência, pela regra ou por um ajuste de até um mês: para listar fevereiro,
     * olha janeiro, fevereiro e março e fica com o que cai em fevereiro. Por isso um mês pode ter duas ocorrências do
     * mesmo aluguel, ou nenhuma.
     */
    private static List<Previsto> pendentesEPuladosNoMes(
            Recorrencia recorrencia, Map<Chave, Ocorrencia> porMes, YearMonth mes, LocalDate hoje) {
        List<Previsto> doMes = new ArrayList<>();
        for (YearMonth ref = mes.minusMonths(1); !ref.isAfter(mes.plusMonths(1)); ref = ref.plusMonths(1)) {
            Previsto previsto = naoConfirmado(recorrencia, ref, porMes, hoje);
            if (previsto != null
                    && previsto.situacao() != SituacaoPrevisto.ATRASADO
                    && YearMonth.from(previsto.data()).equals(mes)) {
                doMes.add(previsto);
            }
        }
        return doMes;
    }

    /** Null se o mês de referência não existe na recorrência ou se já foi confirmado. */
    private static Previsto naoConfirmado(
            Recorrencia recorrencia, YearMonth ref, Map<Chave, Ocorrencia> porMes, LocalDate hoje) {
        if (!recorrencia.temMesDeReferencia(ref)) {
            return null;
        }
        Ocorrencia ocorrencia = porMes.get(new Chave(recorrencia.getId(), ref));
        if (ocorrencia != null && ocorrencia.isConfirmada()) {
            return null;
        }
        boolean ajustada = ocorrencia != null && ocorrencia.getDataAjustada() != null;
        LocalDate data = ajustada ? ocorrencia.getDataAjustada() : recorrencia.dataPelaRegra(ref);
        SituacaoPrevisto situacao;
        if (ocorrencia != null && ocorrencia.isPulada()) {
            situacao = SituacaoPrevisto.PULADO;
        } else if (data.isBefore(hoje)) {
            situacao = SituacaoPrevisto.ATRASADO;
        } else if (data.isEqual(hoje)) {
            situacao = SituacaoPrevisto.A_CONFIRMAR;
        } else {
            situacao = SituacaoPrevisto.PREVISTO;
        }
        // Valor, conta e categoria atuais: editar a recorrência muda todos os pendentes, inclusive os atrasados
        return new Previsto(
                recorrencia.getId(),
                ref,
                recorrencia.getNome(),
                recorrencia.getTipo(),
                situacao,
                data,
                ajustada,
                recorrencia.getValor(),
                recorrencia.getContaId(),
                recorrencia.getCartaoId(),
                recorrencia.getCategoriaId(),
                null,
                null,
                data,
                dataDaRegra(recorrencia, ref, data, ajustada));
    }

    /**
     * Pela data do lançamento, e não pelo mês de referência: quem confirmou com meses de atraso vê o confirmado no
     * mês em que o dinheiro entrou ou saiu. Valor, data, conta e categoria são os do lançamento.
     */
    private static List<Previsto> confirmadosNoMes(
            List<Recorrencia> recorrencias,
            List<Ocorrencia> ocorrencias,
            List<Lancamento> lancamentosDoMes,
            YearMonth mes) {
        Map<UUID, Recorrencia> recorrenciaPorId =
                recorrencias.stream().collect(Collectors.toMap(Recorrencia::getId, Function.identity()));
        Map<UUID, Ocorrencia> ocorrenciaPorLancamento = ocorrencias.stream()
                .filter(o -> o.getLancamentoId() != null)
                .collect(Collectors.toMap(Ocorrencia::getLancamentoId, Function.identity()));

        List<Previsto> confirmados = new ArrayList<>();
        for (Lancamento lancamento : lancamentosDoMes) {
            Ocorrencia ocorrencia = ocorrenciaPorLancamento.get(lancamento.getId());
            if (ocorrencia == null || !YearMonth.from(lancamento.getData()).equals(mes)) {
                continue;
            }
            Recorrencia recorrencia = recorrenciaPorId.get(ocorrencia.getRecorrenciaId());
            confirmados.add(new Previsto(
                    recorrencia.getId(),
                    ocorrencia.getMesReferencia(),
                    recorrencia.getNome(),
                    recorrencia.getTipo(),
                    SituacaoPrevisto.CONFIRMADO,
                    lancamento.getData(),
                    false,
                    lancamento.getValor(),
                    lancamento.getContaId(),
                    null,
                    lancamento.getCategoriaId(),
                    lancamento.getId(),
                    null,
                    dataPrevista(recorrencia, ocorrencia),
                    dataDaRegra(recorrencia, ocorrencia)));
        }
        return confirmados;
    }

    /**
     * Pela data da compra, e não pelo mês da fatura em que ela cai. Valor, data, cartão e categoria são os da compra.
     */
    private static List<Previsto> confirmadosNoCartao(
            List<Recorrencia> recorrencias, List<Ocorrencia> ocorrencias, List<Compra> comprasDoMes, YearMonth mes) {
        Map<UUID, Recorrencia> recorrenciaPorId =
                recorrencias.stream().collect(Collectors.toMap(Recorrencia::getId, Function.identity()));
        Map<UUID, Ocorrencia> ocorrenciaPorCompra = ocorrencias.stream()
                .filter(o -> o.getCompraId() != null)
                .collect(Collectors.toMap(Ocorrencia::getCompraId, Function.identity()));

        List<Previsto> confirmados = new ArrayList<>();
        for (Compra compra : comprasDoMes) {
            Ocorrencia ocorrencia = ocorrenciaPorCompra.get(compra.getId());
            if (ocorrencia == null || !YearMonth.from(compra.getData()).equals(mes)) {
                continue;
            }
            Recorrencia recorrencia = recorrenciaPorId.get(ocorrencia.getRecorrenciaId());
            confirmados.add(new Previsto(
                    recorrencia.getId(),
                    ocorrencia.getMesReferencia(),
                    recorrencia.getNome(),
                    recorrencia.getTipo(),
                    SituacaoPrevisto.CONFIRMADO,
                    compra.getData(),
                    false,
                    compra.getValor(),
                    null,
                    compra.getCartaoId(),
                    compra.getCategoriaId(),
                    null,
                    compra.getId(),
                    dataPrevista(recorrencia, ocorrencia),
                    dataDaRegra(recorrencia, ocorrencia)));
        }
        return confirmados;
    }

    /** O dia em que a ocorrência confirmada era esperada: o do ajuste, se houve, ou o da regra. */
    private static LocalDate dataPrevista(Recorrencia recorrencia, Ocorrencia ocorrencia) {
        return ocorrencia.getDataAjustada() != null
                ? ocorrencia.getDataAjustada()
                : recorrencia.dataPelaRegra(ocorrencia.getMesReferencia());
    }

    private static LocalDate dataDaRegra(Recorrencia recorrencia, Ocorrencia ocorrencia) {
        return dataDaRegra(
                recorrencia,
                ocorrencia.getMesReferencia(),
                dataPrevista(recorrencia, ocorrencia),
                ocorrencia.getDataAjustada() != null);
    }

    /** Só quando a regra moveu o dia para dia de banco; um ajuste à mão não precisa de explicação. */
    private static LocalDate dataDaRegra(
            Recorrencia recorrencia, YearMonth ref, LocalDate dataPrevista, boolean ajustada) {
        if (ajustada) {
            return null;
        }
        LocalDate semAjuste = recorrencia.dataSemAjuste(ref);
        return semAjuste.equals(dataPrevista) ? null : semAjuste;
    }

    private record Chave(UUID recorrenciaId, YearMonth mesReferencia) {}
}
