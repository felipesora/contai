package br.com.contai.domain.cartao.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * Uma compra parcelada feita antes de entrar no app, como a pessoa lembra dela (ADR 0027). O app calcula o resto em
 * {@link #oQueFalta}, a única conta do cadastro do cartão e da tela avulsa.
 *
 * @param valorTotal o da compra inteira, negativo
 * @param parcelas as da compra inteira
 * @param pagas as das faturas anteriores à atual, também a de uma fatura fechada que ainda não foi paga
 * @param faturaAtualIncluida se a parcela da fatura atual já está no app, por exemplo no valor inicial dela
 * @param faturaAtual a que a pessoa viu na tela ao responder
 */
public record ParceladaInformada(
        BigDecimal valorTotal, int parcelas, int pagas, boolean faturaAtualIncluida, YearMonth faturaAtual) {

    private static final int MINIMO_DE_PARCELAS = 2;
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");

    /**
     * As parcelas que o app precisa criar. A sobra dos centavos é da primeira da compra inteira, como em
     * {@link Compra#valorDaParcela}: se ela não vai ser criada, as que faltam são todas iguais.
     *
     * @param atual a fatura que recebe as compras de hoje
     */
    public CompraEmAndamento oQueFalta(YearMonth atual) {
        BigDecimal total = Compra.validarValor(TipoCompra.COMPRA, valorTotal);
        if (parcelas < MINIMO_DE_PARCELAS || parcelas > Compra.MAXIMO_DE_PARCELAS) {
            throw new RegraDeNegocioException("Uma compra parcelada tem de " + MINIMO_DE_PARCELAS + " a "
                    + Compra.MAXIMO_DE_PARCELAS + " parcelas.");
        }
        if (pagas < 0 || pagas >= parcelas) {
            throw new RegraDeNegocioException("As parcelas já pagas devem ser de 0 a " + (parcelas - 1) + ".");
        }
        Compra.exigirUmCentavoPorParcela(total, parcelas);
        // A fatura pode fechar com a tela aberta. Sem conferir, tudo entraria um mês adiante, sem aviso
        if (!atual.equals(faturaAtual)) {
            throw new RegraDeNegocioException("A fatura atual agora é a de " + MES.format(atual)
                    + ". Confira de novo quantas parcelas você já pagou.");
        }

        int anteriores = faturaAtualIncluida ? pagas + 1 : pagas;
        int faltam = parcelas - anteriores;
        if (faltam == 0) {
            throw new RegraDeNegocioException(
                    "Não falta nenhuma parcela: a última já está na fatura de " + MES.format(atual) + ".");
        }
        long centavos = Compra.emCentavos(total);
        long valor = anteriores == 0 ? centavos : centavos / parcelas * faltam;
        YearMonth primeira = faturaAtualIncluida ? atual.plusMonths(1) : atual;
        return new CompraEmAndamento(BigDecimal.valueOf(valor, 2), faltam, anteriores, primeira);
    }
}
