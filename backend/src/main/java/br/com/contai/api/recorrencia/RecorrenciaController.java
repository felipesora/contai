package br.com.contai.api.recorrencia;

import br.com.contai.api.recorrencia.dto.CriarRecorrenciaRequest;
import br.com.contai.api.recorrencia.dto.EditarRecorrenciaRequest;
import br.com.contai.api.recorrencia.dto.EncerrarRecorrenciaRequest;
import br.com.contai.api.recorrencia.dto.PrimeiraDataResponse;
import br.com.contai.api.recorrencia.dto.RecorrenciaResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.recorrencia.usecase.CriarRecorrenciaUseCase;
import br.com.contai.application.recorrencia.usecase.EditarRecorrenciaUseCase;
import br.com.contai.application.recorrencia.usecase.EncerrarRecorrenciaUseCase;
import br.com.contai.application.recorrencia.usecase.ExcluirRecorrenciaUseCase;
import br.com.contai.application.recorrencia.usecase.ListarRecorrenciasUseCase;
import br.com.contai.application.recorrencia.usecase.PrimeiraDataUseCase;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import br.com.contai.domain.shared.model.TipoRegraDeData;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Cadastro de recorrências, em uma conta ou em um cartão (ADR 0026 e 0027). Previstos e confirmação ficam no
 * PrevistoController.
 */
@RestController
@RequestMapping("/api/recorrencias")
public class RecorrenciaController {

    private final ListarRecorrenciasUseCase listar;
    private final CriarRecorrenciaUseCase criar;
    private final EditarRecorrenciaUseCase editar;
    private final EncerrarRecorrenciaUseCase encerrar;
    private final ExcluirRecorrenciaUseCase excluir;
    private final PrimeiraDataUseCase primeiraData;

    public RecorrenciaController(
            ListarRecorrenciasUseCase listar,
            CriarRecorrenciaUseCase criar,
            EditarRecorrenciaUseCase editar,
            EncerrarRecorrenciaUseCase encerrar,
            ExcluirRecorrenciaUseCase excluir,
            PrimeiraDataUseCase primeiraData) {
        this.listar = listar;
        this.criar = criar;
        this.editar = editar;
        this.encerrar = encerrar;
        this.excluir = excluir;
        this.primeiraData = primeiraData;
    }

    /** As não encerradas, ou só as encerradas com {@code ?encerradas=true}; em ordem de nome. */
    @GetMapping
    public List<RecorrenciaResponse> listar(@RequestParam(defaultValue = "false") boolean encerradas) {
        return listar.executar(encerradas).stream().map(RecorrenciaResponse::de).toList();
    }

    /**
     * Em que dia cai a primeira ocorrência de uma recorrência ainda não criada, e se já passou: {@code GET
     * /api/recorrencias/primeira-data?tipo=RECEITA&frequencia=MENSAL&regraTipo=DIA_UTIL&regraNumero=5&inicio=2026-12}.
     * Com {@code noCartao=true}, a data não passa para dia de banco. Não grava nada. Os parâmetros não são obrigatórios
     * no Spring: o que falta ou não vale responde 422 com as mensagens da criação.
     */
    @GetMapping("/primeira-data")
    public PrimeiraDataResponse primeiraData(
            @RequestParam(required = false) TipoMovimento tipo,
            @RequestParam(required = false) Frequencia frequencia,
            @RequestParam(required = false) Integer mesDoAno,
            @RequestParam(required = false) TipoRegraDeData regraTipo,
            @RequestParam(required = false) Integer regraNumero,
            @RequestParam(defaultValue = "false") boolean noCartao,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth inicio) {
        RegraDeData regra = new RegraDeData(regraTipo, regraNumero);
        return PrimeiraDataResponse.de(primeiraData.executar(tipo, frequencia, mesDoAno, regra, noCartao, inicio));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecorrenciaResponse criar(@Valid @RequestBody CriarRecorrenciaRequest request) {
        return RecorrenciaResponse.de(criar.executar(
                request.nome(),
                request.tipo(),
                ValorMonetario.ler(request.valor()),
                request.contaId(),
                request.cartaoId(),
                request.categoriaId(),
                request.frequencia(),
                request.mesDoAno(),
                request.regra().paraDominio(),
                request.inicio(),
                request.fim()));
    }

    /** Recorrência encerrada: 422. {@code categoriaId} ausente ou nulo tira a categoria. */
    @PutMapping("/{id}")
    public RecorrenciaResponse editar(@PathVariable UUID id, @Valid @RequestBody EditarRecorrenciaRequest request) {
        return RecorrenciaResponse.de(editar.executar(
                id,
                request.nome(),
                ValorMonetario.ler(request.valor()),
                request.contaId(),
                request.cartaoId(),
                request.categoriaId(),
                request.regra().paraDominio()));
    }

    /**
     * O último mês pode ser passado: os atrasados depois dele somem. Antes do início, antes do último confirmado ou
     * recorrência já encerrada: 422.
     */
    @PostMapping("/{id}/encerrar")
    public RecorrenciaResponse encerrar(@PathVariable UUID id, @RequestBody EncerrarRecorrenciaRequest request) {
        return RecorrenciaResponse.de(encerrar.executar(id, request.ultimoMes()));
    }

    /** Com algum mês confirmado: 422, sugerindo encerrar. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        excluir.executar(id);
    }
}
