package br.com.contai.api.lancamento;

import br.com.contai.api.lancamento.dto.CriarLancamentoRequest;
import br.com.contai.api.lancamento.dto.EditarLancamentoRequest;
import br.com.contai.api.lancamento.dto.LancamentoDoMesResponse;
import br.com.contai.api.lancamento.dto.LancamentoResponse;
import br.com.contai.api.lancamento.dto.TrocarCategoriaRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.EditarLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.ExcluirLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.LancamentosDoMesUseCase;
import br.com.contai.application.lancamento.usecase.ListarLancamentosUseCase;
import br.com.contai.application.lancamento.usecase.TrocarCategoriaUseCase;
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
    private final LancamentosDoMesUseCase doMes;
    private final TrocarCategoriaUseCase trocarCategoria;

    public LancamentoController(
            ListarLancamentosUseCase listar,
            CriarLancamentoUseCase criar,
            EditarLancamentoUseCase editar,
            ExcluirLancamentoUseCase excluir,
            LancamentosDoMesUseCase doMes,
            TrocarCategoriaUseCase trocarCategoria) {
        this.listar = listar;
        this.criar = criar;
        this.editar = editar;
        this.excluir = excluir;
        this.doMes = doMes;
        this.trocarCategoria = trocarCategoria;
    }

    /** Extrato da conta no mês: {@code GET /api/lancamentos?contaId=...&mes=2026-12}. */
    @GetMapping
    public List<LancamentoResponse> listar(
            @RequestParam UUID contaId, @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return listar.executar(contaId, mes).stream()
                .map(LancamentoResponse::de)
                .toList();
    }

    /**
     * Lançamentos do mês de todas as contas, do mais novo para o mais antigo:
     * {@code GET /api/lancamentos/do-mes?mes=2026-12}. A transferência vem como um item só; o saldo inicial não vem.
     */
    @GetMapping("/do-mes")
    public List<LancamentoDoMesResponse> doMes(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return doMes.executar(mes).stream().map(LancamentoDoMesResponse::de).toList();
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

    /**
     * Só a categoria, sem os outros campos: {@code PATCH /api/lancamentos/{id}/categoria}. {@code categoriaId} ausente
     * ou nulo tira a categoria. Transferência, saldo inicial, conta arquivada, tipo diferente ou categoria arquivada
     * que o lançamento não usa: 422.
     */
    @PatchMapping("/{id}/categoria")
    public LancamentoResponse trocarCategoria(@PathVariable UUID id, @RequestBody TrocarCategoriaRequest request) {
        return LancamentoResponse.de(trocarCategoria.executar(id, request.categoriaId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        excluir.executar(id);
    }
}
