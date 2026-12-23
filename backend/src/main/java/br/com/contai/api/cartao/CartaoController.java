package br.com.contai.api.cartao;

import br.com.contai.api.cartao.dto.CartaoResponse;
import br.com.contai.api.cartao.dto.CriarCartaoRequest;
import br.com.contai.api.cartao.dto.EditarCartaoRequest;
import br.com.contai.api.cartao.dto.ResumoDaFaturaResponse;
import br.com.contai.application.cartao.usecase.ArquivarCartaoUseCase;
import br.com.contai.application.cartao.usecase.CriarCartaoUseCase;
import br.com.contai.application.cartao.usecase.DesarquivarCartaoUseCase;
import br.com.contai.application.cartao.usecase.EditarCartaoUseCase;
import br.com.contai.application.cartao.usecase.ExcluirCartaoUseCase;
import br.com.contai.application.cartao.usecase.FaturasEmAbertoUseCase;
import br.com.contai.application.cartao.usecase.ListarCartoesUseCase;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoRegraDeData;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Cadastro de cartões de crédito (ADR 0027). */
@RestController
@RequestMapping("/api/cartoes")
public class CartaoController {

    private final ListarCartoesUseCase listar;
    private final CriarCartaoUseCase criar;
    private final EditarCartaoUseCase editar;
    private final ArquivarCartaoUseCase arquivar;
    private final DesarquivarCartaoUseCase desarquivar;
    private final ExcluirCartaoUseCase excluir;
    private final FaturasEmAbertoUseCase faturasEmAberto;

    public CartaoController(
            ListarCartoesUseCase listar,
            CriarCartaoUseCase criar,
            EditarCartaoUseCase editar,
            ArquivarCartaoUseCase arquivar,
            DesarquivarCartaoUseCase desarquivar,
            ExcluirCartaoUseCase excluir,
            FaturasEmAbertoUseCase faturasEmAberto) {
        this.listar = listar;
        this.criar = criar;
        this.editar = editar;
        this.arquivar = arquivar;
        this.desarquivar = desarquivar;
        this.excluir = excluir;
        this.faturasEmAberto = faturasEmAberto;
    }

    /** Cartões ativos, ou só os arquivados com {@code ?arquivados=true}; em ordem de nome. */
    @GetMapping
    public List<CartaoResponse> listar(@RequestParam(defaultValue = "false") boolean arquivados) {
        return listar.executar(arquivados).stream().map(CartaoResponse::de).toList();
    }

    /**
     * As faturas em aberto de um cartão ainda não criado: a aberta e, antes dela, as fechadas que ainda não venceram.
     * Não grava nada. Os parâmetros não são obrigatórios no Spring: o que falta ou não vale responde 422 com as
     * mensagens da criação.
     */
    @GetMapping("/datas")
    public List<ResumoDaFaturaResponse> datas(
            @RequestParam(required = false) TipoRegraDeData fechamentoTipo,
            @RequestParam(required = false) Integer fechamentoNumero,
            @RequestParam(required = false) TipoRegraDeData vencimentoTipo,
            @RequestParam(required = false) Integer vencimentoNumero) {
        RegraDeData fechamento = new RegraDeData(fechamentoTipo, fechamentoNumero);
        RegraDeData vencimento = new RegraDeData(vencimentoTipo, vencimentoNumero);
        RegrasDoCartao regras = new RegrasDoCartao(fechamento, vencimento);
        return faturasEmAberto.executar(regras).stream()
                .map(ResumoDaFaturaResponse::de)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CartaoResponse criar(@Valid @RequestBody CriarCartaoRequest request) {
        return CartaoResponse.de(criar.executar(
                request.nome(),
                request.regras(),
                request.contaId(),
                request.limiteOuNulo(),
                request.iniciais(),
                request.parceladas(),
                request.parcelasNoFormatoAntigo()));
    }

    /** Mudar as datas recalcula a fatura das compras que o app colocou. Cartão arquivado: 422. */
    @PutMapping("/{id}")
    public CartaoResponse editar(@PathVariable UUID id, @Valid @RequestBody EditarCartaoRequest request) {
        return CartaoResponse.de(
                editar.executar(id, request.nome(), request.regras(), request.contaId(), request.limiteOuNulo()));
    }

    /** Com fatura por pagar, contando as parcelas futuras: 422. */
    @PostMapping("/{id}/arquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void arquivar(@PathVariable UUID id) {
        arquivar.executar(id);
    }

    /** Cartão que já está ativo: 422. */
    @PostMapping("/{id}/desarquivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desarquivar(@PathVariable UUID id) {
        desarquivar.executar(id);
    }

    /** Com compras ou usado por uma recorrência: 422, sugerindo arquivar. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        excluir.executar(id);
    }
}
