package br.com.contai.api.investimento;

import br.com.contai.api.investimento.dto.CriarInvestimentoRequest;
import br.com.contai.api.investimento.dto.DetalheDoInvestimentoResponse;
import br.com.contai.api.investimento.dto.EditarInvestimentoRequest;
import br.com.contai.api.investimento.dto.InvestimentosResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.investimento.usecase.ArquivarInvestimentoUseCase;
import br.com.contai.application.investimento.usecase.CriarInvestimentoUseCase;
import br.com.contai.application.investimento.usecase.DesarquivarInvestimentoUseCase;
import br.com.contai.application.investimento.usecase.DetalharInvestimentoUseCase;
import br.com.contai.application.investimento.usecase.EditarInvestimentoUseCase;
import br.com.contai.application.investimento.usecase.ExcluirInvestimentoUseCase;
import br.com.contai.application.investimento.usecase.ListarInvestimentosUseCase;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Os produtos de investimento, que são contas do tipo INVESTIMENTO, com o rendimento calculado (ADR 0030). */
@RestController
@RequestMapping("/api/investimentos")
public class InvestimentoController {

    private final ListarInvestimentosUseCase listar;
    private final DetalharInvestimentoUseCase detalhar;
    private final CriarInvestimentoUseCase criar;
    private final EditarInvestimentoUseCase editar;
    private final ArquivarInvestimentoUseCase arquivar;
    private final DesarquivarInvestimentoUseCase desarquivar;
    private final ExcluirInvestimentoUseCase excluir;

    public InvestimentoController(
            ListarInvestimentosUseCase listar,
            DetalharInvestimentoUseCase detalhar,
            CriarInvestimentoUseCase criar,
            EditarInvestimentoUseCase editar,
            ArquivarInvestimentoUseCase arquivar,
            DesarquivarInvestimentoUseCase desarquivar,
            ExcluirInvestimentoUseCase excluir) {
        this.listar = listar;
        this.detalhar = detalhar;
        this.criar = criar;
        this.editar = editar;
        this.arquivar = arquivar;
        this.desarquivar = desarquivar;
        this.excluir = excluir;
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

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DetalheDoInvestimentoResponse criar(@Valid @RequestBody CriarInvestimentoRequest request) {
        CriarInvestimentoRequest.JaAplicado jaAplicado = request.jaAplicado();
        if (jaAplicado != null) {
            String valorHoje = jaAplicado.valorHoje();
            return DetalheDoInvestimentoResponse.de(criar.comJaAplicado(
                    request.nome(),
                    request.tipo(),
                    request.instituicao(),
                    ValorMonetario.ler(jaAplicado.aplicado()),
                    valorHoje == null ? null : ValorMonetario.ler(valorHoje)));
        }
        CriarInvestimentoRequest.Aplicacao aplicacao = request.aplicacao();
        return DetalheDoInvestimentoResponse.de(criar.comAplicacao(
                request.nome(),
                request.tipo(),
                request.instituicao(),
                aplicacao.contaId(),
                ValorMonetario.ler(aplicacao.valor()),
                aplicacao.data(),
                aplicacao.incluido()));
    }

    @PutMapping("/{id}")
    public DetalheDoInvestimentoResponse editar(
            @PathVariable UUID id, @Valid @RequestBody EditarInvestimentoRequest request) {
        return DetalheDoInvestimentoResponse.de(editar.executar(
                id,
                request.nome(),
                request.tipo(),
                request.instituicao(),
                ValorMonetario.ler(request.aplicadoInicial())));
    }

    @PostMapping("/{id}/arquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void arquivar(@PathVariable UUID id) {
        arquivar.executar(id);
    }

    @PostMapping("/{id}/desarquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desarquivar(@PathVariable UUID id) {
        desarquivar.executar(id);
    }

    /** Só sem movimentações; com elas, 422: arquive. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        excluir.executar(id);
    }
}
