package br.com.contai.api.categoria;

import br.com.contai.api.categoria.dto.CategoriaResponse;
import br.com.contai.api.categoria.dto.CriarCategoriaRequest;
import br.com.contai.api.categoria.dto.RenomearCategoriaRequest;
import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.categoria.usecase.CriarCategoriaUseCase;
import br.com.contai.application.categoria.usecase.DesarquivarCategoriaUseCase;
import br.com.contai.application.categoria.usecase.ListarCategoriasUseCase;
import br.com.contai.application.categoria.usecase.RenomearCategoriaUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

    private final ListarCategoriasUseCase listar;
    private final CriarCategoriaUseCase criar;
    private final RenomearCategoriaUseCase renomear;
    private final ArquivarCategoriaUseCase arquivar;
    private final DesarquivarCategoriaUseCase desarquivar;

    public CategoriaController(
            ListarCategoriasUseCase listar,
            CriarCategoriaUseCase criar,
            RenomearCategoriaUseCase renomear,
            ArquivarCategoriaUseCase arquivar,
            DesarquivarCategoriaUseCase desarquivar) {
        this.listar = listar;
        this.criar = criar;
        this.renomear = renomear;
        this.arquivar = arquivar;
        this.desarquivar = desarquivar;
    }

    /** Categorias ativas, ou só as arquivadas com {@code ?arquivadas=true}; em ordem de tipo e nome. */
    @GetMapping
    public List<CategoriaResponse> listar(@RequestParam(defaultValue = "false") boolean arquivadas) {
        return listar.executar(arquivadas).stream().map(CategoriaResponse::de).toList();
    }

    /** Nome repetido no mesmo tipo, mesmo de uma arquivada: 422. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaResponse criar(@Valid @RequestBody CriarCategoriaRequest request) {
        return CategoriaResponse.de(criar.executar(request.nome(), request.tipo()));
    }

    /** Categoria arquivada ou nome repetido: 422. */
    @PutMapping("/{id}")
    public CategoriaResponse renomear(@PathVariable UUID id, @Valid @RequestBody RenomearCategoriaRequest request) {
        return CategoriaResponse.de(renomear.executar(id, request.nome()));
    }

    @PostMapping("/{id}/arquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void arquivar(@PathVariable UUID id) {
        arquivar.executar(id);
    }

    /** Categoria que já está ativa: 422. */
    @PostMapping("/{id}/desarquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desarquivar(@PathVariable UUID id) {
        desarquivar.executar(id);
    }
}
