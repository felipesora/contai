package br.com.contai.api.conta.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.domain.conta.model.TipoConta;
import java.time.LocalDate;
import java.util.UUID;

public record ContaResponse(
        UUID id,
        String nome,
        TipoConta tipo,
        String instituicao,
        String produto,
        String saldoInformado,
        LocalDate dataReferencia,
        boolean arquivada,
        String saldoAtual) {

    public static ContaResponse de(ContaDto conta) {
        return new ContaResponse(
                conta.id(),
                conta.nome(),
                conta.tipo(),
                conta.instituicao(),
                conta.produto(),
                ValorMonetario.escrever(conta.saldoInformado()),
                conta.dataReferencia(),
                conta.arquivada(),
                ValorMonetario.escrever(conta.saldoAtual()));
    }
}
