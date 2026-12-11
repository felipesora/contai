package br.com.contai.infra.usuario.persistence;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Todo dia às 4h (horário de Brasília), apaga os refresh tokens das famílias que passaram dos 30 dias.
 * Não apaga token solto com expira_em vencido: ele pode ser referenciado por substituido_por e ainda serve
 * para detectar reuso enquanto a família existe.
 */
@Component
class LimpezaTokensRenovacaoJob {

    static final String CRON = "0 0 4 * * *"; // segundo minuto hora dia mês dia-da-semana
    static final String FUSO = "America/Sao_Paulo";

    private static final Logger log = LoggerFactory.getLogger(LimpezaTokensRenovacaoJob.class);

    private final TokenRenovacaoJpaRepository jpa;
    private final Clock clock;

    LimpezaTokensRenovacaoJob(TokenRenovacaoJpaRepository jpa, Clock clock) {
        this.jpa = jpa;
        this.clock = clock;
    }

    @Scheduled(cron = CRON, zone = FUSO)
    @Transactional
    public void apagarFamiliasExpiradas() {
        int apagados = jpa.apagarFamiliasExpiradas(Instant.now(clock));
        log.info("Limpeza de refresh tokens: {} apagados", apagados);
    }
}
