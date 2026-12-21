package br.com.contai.domain.shared.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Em que dia algo cai em cada mês: dia fixo (1 a 31), N-ésimo dia útil (1 a 15) ou último dia do mês
 * (ADR 0025). O número é nulo no último dia do mês.
 */
public record RegraDeData(TipoRegraDeData tipo, Integer numero) {

    private static final int MAIOR_DIA_FIXO = 31;
    // Todo mês tem pelo menos 15 dias úteis nas duas formas de contar, então o dia útil sempre existe.
    private static final int MAIOR_DIA_UTIL = 15;

    public RegraDeData {
        if (tipo == null) {
            throw new RegraDeNegocioException("Informe o tipo da regra de data.");
        }
        switch (tipo) {
            case DIA_FIXO -> validarNumero(numero, MAIOR_DIA_FIXO, "O dia fixo deve ser de 1 a 31.");
            case DIA_UTIL -> validarNumero(numero, MAIOR_DIA_UTIL, "O dia útil deve ser de 1 a 15.");
            case ULTIMO_DIA -> {
                if (numero != null) {
                    throw new RegraDeNegocioException("O último dia do mês não tem número.");
                }
            }
        }
    }

    public static RegraDeData diaFixo(int dia) {
        return new RegraDeData(TipoRegraDeData.DIA_FIXO, dia);
    }

    public static RegraDeData diaUtil(int numero) {
        return new RegraDeData(TipoRegraDeData.DIA_UTIL, numero);
    }

    public static RegraDeData ultimoDia() {
        return new RegraDeData(TipoRegraDeData.ULTIMO_DIA, null);
    }

    /**
     * Data em que a regra cai no mês, já ajustada para um dia de banco: receita antecipa para o dia de banco
     * anterior, despesa passa para o próximo.
     *
     * <p>A data pode cair em outro mês, e até em outro ano: receita no dia 1 de janeiro de 2027 (feriado) vai para
     * 31/12/2026, despesa no dia 31 de janeiro de 2027 (domingo) vai para 01/02. Quem listar o que cai num mês
     * precisa calcular também o mês anterior e o seguinte.
     */
    public LocalDate dataEm(YearMonth mes, TipoMovimento movimento) {
        LocalDate data = diaAchado(mes, movimento);
        while (!DiasUteis.isDiaDeBanco(data)) {
            data = movimento == TipoMovimento.RECEITA ? data.minusDays(1) : data.plusDays(1);
        }
        return data;
    }

    /**
     * O dia da regra sem passar para dia de banco, sempre dentro do mês. É o da cobrança no cartão, que cai no próprio
     * dia mesmo no domingo (ADR 0027).
     */
    public LocalDate dataSemAjuste(YearMonth mes, TipoMovimento movimento) {
        return diaAchado(mes, movimento);
    }

    /** Passo 1 do cálculo, antes do ajuste para dia de banco; sempre dentro do mês. */
    LocalDate diaAchado(YearMonth mes, TipoMovimento movimento) {
        return switch (tipo) {
            case DIA_FIXO -> mes.atDay(Math.min(numero, mes.lengthOfMonth()));
            case ULTIMO_DIA -> mes.atEndOfMonth();
            case DIA_UTIL -> enesimoDiaUtil(mes, movimento);
        };
    }

    private LocalDate enesimoDiaUtil(YearMonth mes, TipoMovimento movimento) {
        int contados = 0;
        for (LocalDate data = mes.atDay(1); !data.isAfter(mes.atEndOfMonth()); data = data.plusDays(1)) {
            if (DiasUteis.contaComoDiaUtil(data, movimento) && ++contados == numero) {
                return data;
            }
        }
        throw new IllegalStateException(mes + " não tem " + numero + " dias úteis.");
    }

    private static void validarNumero(Integer numero, int maior, String mensagemForaDoLimite) {
        if (numero == null) {
            throw new RegraDeNegocioException("Informe o dia.");
        }
        if (numero < 1 || numero > maior) {
            throw new RegraDeNegocioException(mensagemForaDoLimite);
        }
    }
}
