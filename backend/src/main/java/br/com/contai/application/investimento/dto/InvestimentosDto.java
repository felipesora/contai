package br.com.contai.application.investimento.dto;

import br.com.contai.domain.investimento.model.NumerosDoInvestimento;
import java.util.List;

/** Os produtos pedidos e o total só deles. */
public record InvestimentosDto(NumerosDoInvestimento total, List<InvestimentoDto> produtos) {}
