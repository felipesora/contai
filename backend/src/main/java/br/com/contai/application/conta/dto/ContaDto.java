package br.com.contai.application.conta.dto;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ContaDto(
        UUID id,
        String nome,
        TipoConta tipo,
        String instituicao,
        String produto,
        BigDecimal saldoInformado,
        LocalDate dataReferencia,
        boolean arquivada,
        BigDecimal saldoAtual) {

    public static ContaDto de(Conta conta, BigDecimal saldoAtual) {
        return new ContaDto(
                conta.getId(),
                conta.getNome(),
                conta.getTipo(),
                conta.getInstituicao(),
                conta.getProduto(),
                conta.getSaldoInformado(),
                conta.getDataReferencia(),
                conta.isArquivada(),
                saldoAtual);
    }
}
