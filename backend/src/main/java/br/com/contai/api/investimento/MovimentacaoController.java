package br.com.contai.api.investimento;

import br.com.contai.api.investimento.dto.AplicarRequest;
import br.com.contai.api.investimento.dto.DetalheDoInvestimentoResponse;
import br.com.contai.api.investimento.dto.EditarMovimentacaoRequest;
import br.com.contai.api.investimento.dto.ResgatarRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.investimento.usecase.AplicarUseCase;
import br.com.contai.application.investimento.usecase.EditarMovimentacaoUseCase;
import br.com.contai.application.investimento.usecase.ExcluirMovimentacaoUseCase;
import br.com.contai.application.investimento.usecase.ResgatarUseCase;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Aplicações e resgates de um produto. São transferências (ADR 0022), com as regras de um investimento (ADR 0030). */
@RestController
@RequestMapping("/api/investimentos/{id}")
public class MovimentacaoController {

    private final AplicarUseCase aplicar;
    private final ResgatarUseCase resgatar;
    private final EditarMovimentacaoUseCase editar;
    private final ExcluirMovimentacaoUseCase excluir;

    public MovimentacaoController(
            AplicarUseCase aplicar,
            ResgatarUseCase resgatar,
            EditarMovimentacaoUseCase editar,
            ExcluirMovimentacaoUseCase excluir) {
        this.aplicar = aplicar;
        this.resgatar = resgatar;
        this.editar = editar;
        this.excluir = excluir;
    }

    @PostMapping("/aplicacoes")
    @ResponseStatus(HttpStatus.CREATED)
    public DetalheDoInvestimentoResponse aplicar(@PathVariable UUID id, @Valid @RequestBody AplicarRequest request) {
        return DetalheDoInvestimentoResponse.de(aplicar.executar(
                id,
                request.contaId(),
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.descricao(),
                request.incluido()));
    }

    @PostMapping("/resgates")
    @ResponseStatus(HttpStatus.CREATED)
    public DetalheDoInvestimentoResponse resgatar(@PathVariable UUID id, @Valid @RequestBody ResgatarRequest request) {
        return DetalheDoInvestimentoResponse.de(resgatar.executar(
                id,
                request.contaId(),
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.descricao(),
                request.incluido(),
                request.resgatouTudo()));
    }

    @PutMapping("/movimentacoes/{transferenciaId}")
    public DetalheDoInvestimentoResponse editar(
            @PathVariable UUID id,
            @PathVariable UUID transferenciaId,
            @Valid @RequestBody EditarMovimentacaoRequest request) {
        return DetalheDoInvestimentoResponse.de(editar.executar(
                id,
                transferenciaId,
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.descricao(),
                request.incluidoNoSaldoDaConta()));
    }

    @DeleteMapping("/movimentacoes/{transferenciaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id, @PathVariable UUID transferenciaId) {
        excluir.executar(id, transferenciaId);
    }
}
