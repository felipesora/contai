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
        Categoria categoria,
        YearMonth inicio,
        YearMonth fim,
        boolean encerrada) {

    public record Regra(TipoRegraDeData tipo, Integer numero) {}

    /** Pode estar arquivada: a recorrência continua usando a conta até ser editada. */
    public record Conta(UUID id, String nome, boolean arquivada) {}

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
                new Conta(r.conta().id(), r.conta().nome(), r.conta().arquivada()),
                r.categoria() == null
                        ? null
                        : new Categoria(r.categoria().id(), r.categoria().nome()),
                r.inicio(),
                r.fim(),
                r.encerrada());
    }
}
