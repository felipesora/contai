package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoRegraDeData;
import java.util.List;
import java.util.UUID;

/**
 * {@code faturaAtual} é a que recebe as compras de hoje, e {@code aPagar}, as fechadas e atrasadas. {@code
 * limiteDisponivel} é nulo sem limite e desconta tudo que não foi pago, inclusive as parcelas futuras.
 */
public record CartaoResponse(
        UUID id,
        String nome,
        boolean arquivado,
        Regra fechamento,
        Regra vencimento,
        Conta conta,
        String limite,
        FaturaResumidaResponse faturaAtual,
        List<FaturaResumidaResponse> aPagar,
        String limiteDisponivel) {

    public record Regra(TipoRegraDeData tipo, Integer numero) {

        static Regra de(RegraDeData regra) {
            return new Regra(regra.tipo(), regra.numero());
        }
    }

    /** Pode estar arquivada: o cartão continua usando a conta até ser editado. */
    public record Conta(UUID id, String nome, boolean arquivada) {}

    public static CartaoResponse de(CartaoDto cartao) {
        CartaoDto.Conta conta = cartao.conta();
        return new CartaoResponse(
                cartao.id(),
                cartao.nome(),
                cartao.arquivado(),
                Regra.de(cartao.fechamento()),
                Regra.de(cartao.vencimento()),
                new Conta(conta.id(), conta.nome(), conta.arquivada()),
                ValorMonetario.escrever(cartao.limite()),
                FaturaResumidaResponse.de(cartao.faturaAtual()),
                cartao.aPagar().stream().map(FaturaResumidaResponse::de).toList(),
                ValorMonetario.escrever(cartao.limiteDisponivel()));
    }
}
