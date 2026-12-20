package br.com.contai.api.recorrencia;

import br.com.contai.api.cartao.dto.CompraResponse;
import br.com.contai.api.lancamento.dto.LancamentoResponse;
import br.com.contai.api.recorrencia.dto.AjustarDataRequest;
import br.com.contai.api.recorrencia.dto.ConfirmarPrevistoRequest;
import br.com.contai.api.recorrencia.dto.ConfirmarPrevistoResponse;
import br.com.contai.api.recorrencia.dto.PrevistosResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.recorrencia.usecase.AjustarDataPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoNoCartaoUseCase;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.DesfazerPuloUseCase;
import br.com.contai.application.recorrencia.usecase.PrevistosDoMesUseCase;
import br.com.contai.application.recorrencia.usecase.PularPrevistoUseCase;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Previstos das recorrências (ADR 0026): calculados na hora, sem gravar. Pular e ajustar a data gravam uma linha de
 * ocorrência só para aquele mês de referência ({@code yyyy-MM}). Mês de referência que não existe na recorrência:
 * 404.
 */
@RestController
@RequestMapping("/api/recorrencias")
public class PrevistoController {

    private final PrevistosDoMesUseCase previstos;
    private final PularPrevistoUseCase pular;
    private final DesfazerPuloUseCase desfazerPulo;
    private final AjustarDataPrevistoUseCase ajustarData;
    private final ConfirmarPrevistoUseCase confirmar;
    private final ConfirmarPrevistoNoCartaoUseCase confirmarNoCartao;

    public PrevistoController(
            PrevistosDoMesUseCase previstos,
            PularPrevistoUseCase pular,
            DesfazerPuloUseCase desfazerPulo,
            AjustarDataPrevistoUseCase ajustarData,
            ConfirmarPrevistoUseCase confirmar,
            ConfirmarPrevistoNoCartaoUseCase confirmarNoCartao) {
        this.previstos = previstos;
        this.pular = pular;
        this.desfazerPulo = desfazerPulo;
        this.ajustarData = ajustarData;
        this.confirmar = confirmar;
        this.confirmarNoCartao = confirmarNoCartao;
    }

    /** Atrasados de qualquer mês e o resto do mês: {@code GET /api/recorrencias/previstos?mes=2027-01}. */
    @GetMapping("/previstos")
    public PrevistosResponse previstos(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return PrevistosResponse.de(previstos.executar(mes));
    }

    /** Confirmado: 422. Já pulado: 204 sem mudar nada. */
    @PostMapping("/{id}/previstos/{mesReferencia}/pular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pular(
            @PathVariable UUID id, @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mesReferencia) {
        pular.executar(id, mesReferencia);
    }

    /** Sem pulo: 204 sem mudar nada. */
    @PostMapping("/{id}/previstos/{mesReferencia}/desfazer-pulo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desfazerPulo(
            @PathVariable UUID id, @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mesReferencia) {
        desfazerPulo.executar(id, mesReferencia);
    }

    /**
     * {@code {"data":"2027-01-11"}}; nula volta para a regra. Confirmado ou pulado: 422. Data a mais de um mês do mês
     * de referência: 422.
     */
    @PutMapping("/{id}/previstos/{mesReferencia}/data")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ajustarData(
            @PathVariable UUID id,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mesReferencia,
            @RequestBody AjustarDataRequest request) {
        ajustarData.executar(id, mesReferencia, request.data());
    }

    /**
     * Com {@code contaId}, cria a receita ou despesa; com {@code cartaoId}, a compra, sem mexer no saldo. A resposta
     * traz {@code lancamento} ou {@code compra}. Já confirmado ou pulado, data futura, sinal errado, conta ou cartão
     * arquivado, ou fatura já paga: 422.
     */
    @PostMapping("/{id}/previstos/{mesReferencia}/confirmar")
    @ResponseStatus(HttpStatus.CREATED)
    public ConfirmarPrevistoResponse confirmar(
            @PathVariable UUID id,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mesReferencia,
            @Valid @RequestBody ConfirmarPrevistoRequest request) {
        UUID contaId = request.contaId();
        UUID cartaoId = request.cartaoId();
        if ((contaId == null) == (cartaoId == null)) {
            throw new RegraDeNegocioException("Informe a conta ou o cartão: um dos dois.");
        }
        BigDecimal valor = ValorMonetario.ler(request.valor());
        LocalDate data = request.data();
        if (cartaoId != null) {
            CompraDto compra = confirmarNoCartao.executar(id, mesReferencia, valor, data, cartaoId);
            return new ConfirmarPrevistoResponse(null, CompraResponse.de(compra));
        }
        LancamentoDto lancamento = confirmar.executar(id, mesReferencia, valor, data, contaId, request.incluido());
        return new ConfirmarPrevistoResponse(LancamentoResponse.de(lancamento), null);
    }
}
