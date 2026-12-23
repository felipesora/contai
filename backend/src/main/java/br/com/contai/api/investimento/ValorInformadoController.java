package br.com.contai.api.investimento;

import br.com.contai.api.investimento.dto.DetalheDoInvestimentoResponse;
import br.com.contai.api.investimento.dto.ValorRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.investimento.usecase.EditarValorUseCase;
import br.com.contai.application.investimento.usecase.ExcluirValorUseCase;
import br.com.contai.application.investimento.usecase.InformarValorUseCase;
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

/** Quanto a pessoa diz que o produto vale, um por dia (ADR 0030). */
@RestController
@RequestMapping("/api/investimentos/{id}/valores")
public class ValorInformadoController {

    private final InformarValorUseCase informar;
    private final EditarValorUseCase editar;
    private final ExcluirValorUseCase excluir;

    public ValorInformadoController(
            InformarValorUseCase informar, EditarValorUseCase editar, ExcluirValorUseCase excluir) {
        this.informar = informar;
        this.editar = editar;
        this.excluir = excluir;
    }

    /** Se já existe um naquele dia, substitui. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DetalheDoInvestimentoResponse informar(@PathVariable UUID id, @Valid @RequestBody ValorRequest request) {
        return DetalheDoInvestimentoResponse.de(
                informar.executar(id, ValorMonetario.ler(request.valor()), request.data()));
    }

    /** Uma data que já tem outro valor: 422. */
    @PutMapping("/{valorId}")
    public DetalheDoInvestimentoResponse editar(
            @PathVariable UUID id, @PathVariable UUID valorId, @Valid @RequestBody ValorRequest request) {
        return DetalheDoInvestimentoResponse.de(
                editar.executar(id, valorId, ValorMonetario.ler(request.valor()), request.data()));
    }

    @DeleteMapping("/{valorId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id, @PathVariable UUID valorId) {
        excluir.executar(id, valorId);
    }
}
