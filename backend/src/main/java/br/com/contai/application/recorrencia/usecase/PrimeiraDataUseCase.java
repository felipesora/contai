package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.PrimeiraOcorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.stereotype.Service;

/**
 * Ajuda do formulário de criação: em que dia cai a primeira ocorrência e se ela já nasce atrasada. Não grava nada e não
 * usa dados do usuário; feriados e dias úteis ficam só no backend (ADR 0025).
 */
@Service
public class PrimeiraDataUseCase {

    private final Calendario calendario;

    public PrimeiraDataUseCase(Calendario calendario) {
        this.calendario = calendario;
    }

    /** Pelo Calendario, e não pelo relógio direto: a aplicação roda em UTC. */
    public PrimeiraOcorrencia executar(
            TipoMovimento tipo,
            Frequencia frequencia,
            Integer mesDoAno,
            RegraDeData regra,
            boolean noCartao,
            YearMonth inicio) {
        LocalDate hoje = calendario.hoje();
        YearMonth mesAtual = YearMonth.from(hoje);
        return Recorrencia.primeiraOcorrencia(tipo, frequencia, mesDoAno, regra, noCartao, inicio, mesAtual, hoje);
    }
}
