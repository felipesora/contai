package br.com.contai.api.lancamento;

import br.com.contai.api.lancamento.dto.CriarTransferenciaRequest;
import br.com.contai.api.lancamento.dto.EditarTransferenciaRequest;
import br.com.contai.api.lancamento.dto.TransferenciaResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.lancamento.usecase.EditarTransferenciaUseCase;
import br.com.contai.application.lancamento.usecase.ExcluirTransferenciaUseCase;
import br.com.contai.application.lancamento.usecase.RecusarTransferenciaDeProdutoUseCase;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Uma transferência são duas linhas de lançamento ligadas pelo {@code transferenciaId} (ADR 0022). A que envolve um produto é 422. */
@RestController
@RequestMapping("/api/transferencias")
public class TransferenciaController {

    private final RecusarTransferenciaDeProdutoUseCase recusarProduto;
    private final CriarTransferenciaUseCase criar;
    private final EditarTransferenciaUseCase editar;
    private final ExcluirTransferenciaUseCase excluir;

    public TransferenciaController(
            RecusarTransferenciaDeProdutoUseCase recusarProduto,
            CriarTransferenciaUseCase criar,
            EditarTransferenciaUseCase editar,
            ExcluirTransferenciaUseCase excluir) {
        this.recusarProduto = recusarProduto;
        this.criar = criar;
        this.editar = editar;
        this.excluir = excluir;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferenciaResponse criar(@Valid @RequestBody CriarTransferenciaRequest request) {
        recusarProduto.executar(request.contaOrigemId(), request.contaDestinoId());
        return TransferenciaResponse.de(criar.executar(
                request.contaOrigemId(),
                request.contaDestinoId(),
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.descricao(),
                request.incluidoNaOrigem(),
                request.incluidoNoDestino()));
    }

    @PutMapping("/{transferenciaId}")
    public TransferenciaResponse editar(
            @PathVariable UUID transferenciaId, @Valid @RequestBody EditarTransferenciaRequest request) {
        recusarProduto.executar(transferenciaId);
        return TransferenciaResponse.de(editar.executar(
                transferenciaId,
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.descricao(),
                request.incluidoNoSaldoDaOrigem(),
                request.incluidoNoSaldoDoDestino()));
    }

    @DeleteMapping("/{transferenciaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID transferenciaId) {
        recusarProduto.executar(transferenciaId);
        excluir.executar(transferenciaId);
    }
}
