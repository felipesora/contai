package br.com.contai.application.cartao.dto;

import java.util.List;

/**
 * @param sugerida a fatura da data. Fica fora das opções se já foi paga ou se vem antes da primeira do cartão
 * @param opcoes as que a pessoa pode escolher
 */
public record FaturaDaCompraDto(ResumoDaFaturaDto sugerida, List<ResumoDaFaturaDto> opcoes) {}
