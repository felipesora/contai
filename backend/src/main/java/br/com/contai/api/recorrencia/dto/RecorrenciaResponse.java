package br.com.contai.api.recorrencia.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.shared.model.TipoMovimento;
import br.com.contai.domain.shared.model.TipoRegraDeData;
import java.time.YearMonth;
import java.util.UUID;

public record RecorrenciaResponse(
        UUID id,
        String nome,
        TipoMovimento tipo,
        String valor,
        Frequencia frequencia,
        Integer mesDoAno,
        Regra regra,
        Conta conta,
        Cartao cartao,
        Categoria categoria,
        YearMonth inicio,
        YearMonth fim,
        boolean encerrada) {

    public record Regra(TipoRegraDeData tipo, Integer numero) {}

    /** Nula se cai em um cartão. Pode estar arquivada: a recorrência continua usando a conta até ser editada. */
    public record Conta(UUID id, String nome, boolean arquivada) {

        static Conta de(RecorrenciaDto.Conta conta) {
            return conta == null ? null : new Conta(conta.id(), conta.nome(), conta.arquivada());
        }
    }

    /** Nulo se cai em uma conta. Também pode estar arquivado. */
    public record Cartao(UUID id, String nome, boolean arquivado) {

        static Cartao de(RecorrenciaDto.Cartao cartao) {
            return cartao == null ? null : new Cartao(cartao.id(), cartao.nome(), cartao.arquivado());
        }
    }

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {}

    public static RecorrenciaResponse de(RecorrenciaDto r) {
        return new RecorrenciaResponse(
                r.id(),
                r.nome(),
                r.tipo(),
                ValorMonetario.escrever(r.valor()),
                r.frequencia(),
                r.mesDoAno(),
                new Regra(r.regra().tipo(), r.regra().numero()),
                Conta.de(r.conta()),
                Cartao.de(r.cartao()),
                r.categoria() == null
                        ? null
                        : new Categoria(r.categoria().id(), r.categoria().nome()),
                r.inicio(),
                r.fim(),
                r.encerrada());
    }
}
