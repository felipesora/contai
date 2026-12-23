package br.com.contai.api.investimento;

import br.com.contai.api.investimento.dto.DetalheDoInvestimentoResponse;
import br.com.contai.api.investimento.dto.InvestimentosResponse;
import br.com.contai.application.investimento.usecase.DetalharInvestimentoUseCase;
import br.com.contai.application.investimento.usecase.ListarInvestimentosUseCase;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Os produtos de investimento, que são contas do tipo INVESTIMENTO, com o rendimento calculado (ADR 0030). */
@RestController
@RequestMapping("/api/investimentos")
public class InvestimentoController {

    private final ListarInvestimentosUseCase listar;
    private final DetalharInvestimentoUseCase detalhar;

    public InvestimentoController(ListarInvestimentosUseCase listar, DetalharInvestimentoUseCase detalhar) {
        this.listar = listar;
        this.detalhar = detalhar;
    }

    /** Produtos ativos, ou só os arquivados com {@code ?arquivados=true}, com o total dos que vieram. */
    @GetMapping
    public InvestimentosResponse listar(@RequestParam(defaultValue = "false") boolean arquivados) {
        return InvestimentosResponse.de(listar.executar(arquivados));
    }

    /** Também de produto arquivado. Conta de outro tipo ou de outro usuário: 404. */
    @GetMapping("/{id}")
    public DetalheDoInvestimentoResponse detalhar(@PathVariable UUID id) {
        return DetalheDoInvestimentoResponse.de(detalhar.executar(id));
    }
}
