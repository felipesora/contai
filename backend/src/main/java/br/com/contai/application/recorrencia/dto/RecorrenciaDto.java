package br.com.contai.application.recorrencia.dto;

import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

/** A recorrência com os nomes para a tela, que podem ser de itens arquivados. Conta ou cartão: o outro é nulo. */
public record RecorrenciaDto(
        UUID id,
        String nome,
        TipoMovimento tipo,
        BigDecimal valor,
        Frequencia frequencia,
        Integer mesDoAno,
        RegraDeData regra,
        Conta conta,
        Cartao cartao,
        Categoria categoria,
        YearMonth inicio,
        YearMonth fim,
        boolean encerrada) {

    public record Conta(UUID id, String nome, boolean arquivada) {

        public static Conta de(br.com.contai.domain.conta.model.Conta conta) {
            return conta == null ? null : new Conta(conta.getId(), conta.getNome(), conta.isArquivada());
        }
    }

    public record Cartao(UUID id, String nome, boolean arquivado) {

        public static Cartao de(br.com.contai.domain.cartao.model.Cartao cartao) {
            return cartao == null ? null : new Cartao(cartao.getId(), cartao.getNome(), cartao.isArquivado());
        }
    }

    /** Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {

        public static Categoria de(br.com.contai.domain.categoria.model.Categoria categoria) {
            return categoria == null ? null : new Categoria(categoria.getId(), categoria.getNome());
        }
    }

    public static RecorrenciaDto de(
            Recorrencia recorrencia,
            br.com.contai.domain.conta.model.Conta conta,
            br.com.contai.domain.cartao.model.Cartao cartao,
            br.com.contai.domain.categoria.model.Categoria categoria,
            YearMonth mesAtual) {
        return new RecorrenciaDto(
                recorrencia.getId(),
                recorrencia.getNome(),
                recorrencia.getTipo(),
                recorrencia.getValor(),
                recorrencia.getFrequencia(),
                recorrencia.getMesDoAno(),
                recorrencia.getRegra(),
                Conta.de(conta),
                Cartao.de(cartao),
                Categoria.de(categoria),
                recorrencia.getInicio(),
                recorrencia.getFim(),
                recorrencia.isEncerrada(mesAtual));
    }
}
