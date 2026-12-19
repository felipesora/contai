package br.com.contai.api.recorrencia;

import br.com.contai.api.lancamento.dto.LancamentoResponse;
import br.com.contai.api.recorrencia.dto.AjustarDataRequest;
import br.com.contai.api.recorrencia.dto.ConfirmarPrevistoRequest;
import br.com.contai.api.recorrencia.dto.PrevistosResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.recorrencia.usecase.AjustarDataPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.DesfazerPuloUseCase;
import br.com.contai.application.recorrencia.usecase.PrevistosDoMesUseCase;
import br.com.contai.application.recorrencia.usecase.PularPrevistoUseCase;
import jakarta.validation.Valid;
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

    public PrevistoController(
            PrevistosDoMesUseCase previstos,
            PularPrevistoUseCase pular,
            DesfazerPuloUseCase desfazerPulo,
            AjustarDataPrevistoUseCase ajustarData,
            ConfirmarPrevistoUseCase confirmar) {
        this.previstos = previstos;
        this.pular = pular;
        this.desfazerPulo = desfazerPulo;
        this.ajustarData = ajustarData;
        this.confirmar = confirmar;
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
     * Cria a receita ou despesa e liga o mês a ela; responde como o {@code POST /api/lancamentos}. Já confirmado ou
     * pulado, data futura, sinal errado ou conta arquivada: 422.
     */
    @PostMapping("/{id}/previstos/{mesReferencia}/confirmar")
    @ResponseStatus(HttpStatus.CREATED)
    public LancamentoResponse confirmar(
            @PathVariable UUID id,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mesReferencia,
            @Valid @RequestBody ConfirmarPrevistoRequest request) {
        return LancamentoResponse.de(confirmar.executar(
                id,
                mesReferencia,
                ValorMonetario.ler(request.valor()),
                request.data(),
                request.contaId(),
                request.incluido()));
    }
}
