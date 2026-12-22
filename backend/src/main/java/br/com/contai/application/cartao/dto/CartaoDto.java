package br.com.contai.application.cartao.dto;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * O cartão com o nome da conta e as faturas que importam agora. A conta pode estar arquivada.
 *
 * @param faturaAtual a que recebe as compras de hoje
 * @param aPagar as fechadas e as atrasadas, da mais antiga para a mais nova
 * @param limiteDisponivel o limite menos o que ainda não foi pago, inclusive as parcelas futuras. Nulo sem limite, e
 *     negativo se as compras passaram dele
 */
public record CartaoDto(
        UUID id,
        String nome,
        boolean arquivado,
        RegraDeData fechamento,
        RegraDeData vencimento,
        Conta conta,
        BigDecimal limite,
        FaturaResumidaDto faturaAtual,
        List<FaturaResumidaDto> aPagar,
        BigDecimal limiteDisponivel) {

    public record Conta(UUID id, String nome, boolean arquivada) {}

    /** {@code compras} são todas as do cartão. */
    public static CartaoDto de(
            Cartao cartao,
            br.com.contai.domain.conta.model.Conta conta,
            FaturasDoCartao faturasDoCartao,
            List<Compra> compras,
            LocalDate hoje) {
        List<Fatura> faturas = faturasDoCartao.calcular(compras, hoje);
        Fatura atual = faturasDoCartao.calcular(faturasDoCartao.atual(hoje), compras, hoje);
        List<FaturaResumidaDto> aPagar = faturas.stream()
                .filter(Fatura::isAPagar)
                .map(FaturaResumidaDto::de)
                .toList();
        return new CartaoDto(
                cartao.getId(),
                cartao.getNome(),
                cartao.isArquivado(),
                cartao.getRegras().fechamento(),
                cartao.getRegras().vencimento(),
                new Conta(conta.getId(), conta.getNome(), conta.isArquivada()),
                cartao.getLimite(),
                FaturaResumidaDto.de(atual),
                aPagar,
                limiteDisponivel(cartao, faturas));
    }

    private static BigDecimal limiteDisponivel(Cartao cartao, List<Fatura> faturas) {
        if (cartao.getLimite() == null) {
            return null;
        }
        BigDecimal disponivel = cartao.getLimite();
        for (Fatura fatura : faturas) {
            if (fatura.isDevida()) {
                disponivel = disponivel.add(fatura.total()); // o que a pessoa deve é negativo
            }
        }
        // O crédito de cada fatura já está no total da seguinte: por aqui, só falta o que sobrou na última
        return disponivel.add(faturas.getLast().creditoParaAProxima());
    }
}
