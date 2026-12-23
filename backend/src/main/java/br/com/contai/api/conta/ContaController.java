package br.com.contai.api.conta;

import br.com.contai.api.conta.dto.ContaResponse;
import br.com.contai.api.conta.dto.CorrigirSaldoRequest;
import br.com.contai.api.conta.dto.CriarContaRequest;
import br.com.contai.api.conta.dto.EditarContaRequest;
import br.com.contai.api.conta.dto.LancamentosDeHojeResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.conta.usecase.CorrigirSaldoDeHojeUseCase;
import br.com.contai.application.conta.usecase.CriarContaUseCase;
import br.com.contai.application.conta.usecase.DesarquivarContaUseCase;
import br.com.contai.application.conta.usecase.EditarContaUseCase;
import br.com.contai.application.conta.usecase.ExcluirContaUseCase;
import br.com.contai.application.conta.usecase.ExigirContaComumUseCase;
import br.com.contai.application.conta.usecase.LancamentosDeHojeUseCase;
import br.com.contai.application.conta.usecase.ListarContasUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Só contas comuns: toda rota com {@code id} confere antes, e o id de um investimento é 404. */
@RestController
@RequestMapping("/api/contas")
public class ContaController {

    private final ExigirContaComumUseCase exigirContaComum;
    private final ListarContasUseCase listar;
    private final CriarContaUseCase criar;
    private final EditarContaUseCase editar;
    private final CorrigirSaldoDeHojeUseCase corrigirSaldo;
    private final ArquivarContaUseCase arquivar;
    private final DesarquivarContaUseCase desarquivar;
    private final ExcluirContaUseCase excluir;
    private final LancamentosDeHojeUseCase lancamentosDeHoje;

    public ContaController(
            ExigirContaComumUseCase exigirContaComum,
            ListarContasUseCase listar,
            CriarContaUseCase criar,
            EditarContaUseCase editar,
            CorrigirSaldoDeHojeUseCase corrigirSaldo,
            ArquivarContaUseCase arquivar,
            DesarquivarContaUseCase desarquivar,
            ExcluirContaUseCase excluir,
            LancamentosDeHojeUseCase lancamentosDeHoje) {
        this.exigirContaComum = exigirContaComum;
        this.listar = listar;
        this.criar = criar;
        this.editar = editar;
        this.corrigirSaldo = corrigirSaldo;
        this.arquivar = arquivar;
        this.desarquivar = desarquivar;
        this.excluir = excluir;
        this.lancamentosDeHoje = lancamentosDeHoje;
    }

    /** Contas ativas, ou só as arquivadas com {@code ?arquivadas=true}; cada uma com o saldo atual. */
    @GetMapping
    public List<ContaResponse> listar(@RequestParam(defaultValue = "false") boolean arquivadas) {
        return listar.executar(arquivadas).stream().map(ContaResponse::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContaResponse criar(@Valid @RequestBody CriarContaRequest request) {
        return ContaResponse.de(criar.executar(
                request.nome(), request.tipo(), request.instituicao(), ValorMonetario.ler(request.saldoDeHoje())));
    }

    @PutMapping("/{id}")
    public ContaResponse editar(@PathVariable UUID id, @Valid @RequestBody EditarContaRequest request) {
        exigirContaComum.executar(id);
        return ContaResponse.de(editar.executar(id, request.nome(), request.instituicao()));
    }

    /** Corrige o saldo de hoje: move a data de referência para hoje e recalcula o saldo inicial (ADR 0022). */
    @PutMapping("/{id}/saldo-hoje")
    public ContaResponse corrigirSaldoDeHoje(@PathVariable UUID id, @Valid @RequestBody CorrigirSaldoRequest request) {
        exigirContaComum.executar(id);
        return ContaResponse.de(corrigirSaldo.executar(id, ValorMonetario.ler(request.saldoDeHoje())));
    }

    /** O que a correção do saldo de hoje vai tratar como já incluído, para a tela avisar antes de salvar. */
    @GetMapping("/{id}/saldo-hoje")
    public LancamentosDeHojeResponse lancamentosDeHoje(@PathVariable UUID id) {
        exigirContaComum.executar(id);
        return LancamentosDeHojeResponse.de(lancamentosDeHoje.executar(id));
    }

    @PostMapping("/{id}/arquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void arquivar(@PathVariable UUID id) {
        exigirContaComum.executar(id);
        arquivar.executar(id);
    }

    /** Conta que já está ativa: 422. */
    @PostMapping("/{id}/desarquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desarquivar(@PathVariable UUID id) {
        exigirContaComum.executar(id);
        desarquivar.executar(id);
    }

    /** Só conta sem lançamentos além do saldo inicial; com histórico, a resposta é 422 e a conta é arquivada. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        exigirContaComum.executar(id);
        excluir.executar(id);
    }
}
