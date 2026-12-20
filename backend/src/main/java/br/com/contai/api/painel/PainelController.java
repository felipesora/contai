package br.com.contai.api.painel;

import br.com.contai.api.painel.dto.SaldosResponse;
import br.com.contai.application.painel.usecase.SaldosDoPainelUseCase;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Painel, a tela inicial (ADR 0028). Só lê e soma o que os outros módulos guardam, sem gravar nada. Uma rota por bloco
 * da tela: se uma falhar, o resto continua aparecendo.
 */
@RestController
@RequestMapping("/api/painel")
public class PainelController {

    private final SaldosDoPainelUseCase saldos;

    public PainelController(SaldosDoPainelUseCase saldos) {
        this.saldos = saldos;
    }

    /**
     * Os três cards do topo: {@code GET /api/painel/saldos?mes=2027-01}. Mês inválido: 400. Mais de 24 meses à frente:
     * 422.
     */
    @GetMapping("/saldos")
    public SaldosResponse saldos(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return SaldosResponse.de(saldos.executar(mes));
    }
}
