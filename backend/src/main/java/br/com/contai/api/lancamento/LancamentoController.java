package br.com.contai.api.lancamento;

import br.com.contai.api.lancamento.dto.CriarLancamentoRequest;
import br.com.contai.api.lancamento.dto.EditarLancamentoRequest;
import br.com.contai.api.lancamento.dto.LancamentoResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.EditarLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.ExcluirLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.ListarLancamentosUseCase;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Receitas e despesas. Transferências têm rota própria; o saldo inicial só o sistema mexe. */
@RestController
@RequestMapping("/api/lancamentos")
public class LancamentoController {

    private final ListarLancamentosUseCase listar;
    private final CriarLancamentoUseCase criar;
    private final EditarLancamentoUseCase editar;
    private final ExcluirLancamentoUseCase excluir;

    public LancamentoController(
            ListarLancamentosUseCase listar,
            CriarLancamentoUseCase criar,
            EditarLancamentoUseCase editar,
            ExcluirLancamentoUseCase excluir) {
        this.listar = listar;
        this.criar = criar;
        this.editar = editar;
        this.excluir = excluir;
    }

    /** Extrato da conta no mês: {@code GET /api/lancamentos?contaId=...&mes=2026-12}. */
    @GetMapping
    public List<LancamentoResponse> listar(
            @RequestParam UUID contaId, @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return listar.executar(contaId, mes).stream()
                .map(LancamentoResponse::de)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LancamentoResponse criar(@Valid @RequestBody CriarLancamentoRequest request) {
        return LancamentoResponse.de(criar.executar(
                request.contaId(),
                request.tipo(),
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.descricao(),
                request.categoriaId(),
                request.incluido()));
    }

    /** {@code categoriaId} ausente ou nulo tira a categoria. */
    @PutMapping("/{id}")
    public LancamentoResponse editar(@PathVariable UUID id, @Valid @RequestBody EditarLancamentoRequest request) {
        return LancamentoResponse.de(editar.executar(
                id,
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.descricao(),
                request.categoriaId(),
                request.incluido()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        excluir.executar(id);
    }
}
