package br.com.contai.application.painel.usecase;

import br.com.contai.application.painel.dto.FaturaPrevistaDto;
import br.com.contai.application.shared.Calendario;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quanto a fatura atual de cada cartão ativo deve dar até fechar, só com o que está cadastrado (issue #255, ADR 0028).
 * Fica no painel, e não no módulo do cartão, porque a conta é a do saldo previsto e nenhum módulo depende do painel.
 */
@Service
@Transactional(readOnly = true)
public class FaturasPrevistasUseCase {

    private final CompromissosPendentes compromissos;
    private final Calendario calendario;

    public FaturasPrevistasUseCase(CompromissosPendentes compromissos, Calendario calendario) {
        this.compromissos = compromissos;
        this.calendario = calendario;
    }

    public List<FaturaPrevistaDto> executar() {
        return compromissos.nasFaturasAtuais(calendario.hoje()).stream()
                .map(FaturaPrevistaDto::de)
                .toList();
    }
}
