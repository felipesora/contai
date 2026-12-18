package br.com.contai.api.recorrencia;

import br.com.contai.api.recorrencia.dto.CriarRecorrenciaRequest;
import br.com.contai.api.recorrencia.dto.EditarRecorrenciaRequest;
import br.com.contai.api.recorrencia.dto.RecorrenciaResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.recorrencia.usecase.CriarRecorrenciaUseCase;
import br.com.contai.application.recorrencia.usecase.EditarRecorrenciaUseCase;
import br.com.contai.application.recorrencia.usecase.ListarRecorrenciasUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Cadastro de recorrências de conta (ADR 0026). Previstos, confirmar e encerrar vêm em rotas próprias. */
@RestController
@RequestMapping("/api/recorrencias")
public class RecorrenciaController {

    private final ListarRecorrenciasUseCase listar;
    private final CriarRecorrenciaUseCase criar;
    private final EditarRecorrenciaUseCase editar;

    public RecorrenciaController(
            ListarRecorrenciasUseCase listar, CriarRecorrenciaUseCase criar, EditarRecorrenciaUseCase editar) {
        this.listar = listar;
        this.criar = criar;
        this.editar = editar;
    }

    /** As não encerradas, ou só as encerradas com {@code ?encerradas=true}; em ordem de nome. */
    @GetMapping
    public List<RecorrenciaResponse> listar(@RequestParam(defaultValue = "false") boolean encerradas) {
        return listar.executar(encerradas).stream().map(RecorrenciaResponse::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecorrenciaResponse criar(@Valid @RequestBody CriarRecorrenciaRequest request) {
        return RecorrenciaResponse.de(criar.executar(
                request.nome(),
                request.tipo(),
                ValorMonetario.ler(request.valor()),
                request.contaId(),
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
                request.categoriaId(),
                request.regra().paraDominio()));
    }
}
