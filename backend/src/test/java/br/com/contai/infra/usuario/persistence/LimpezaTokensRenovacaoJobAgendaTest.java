package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.infra.shared.config.AgendamentoConfig;
import java.lang.reflect.Method;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.transaction.annotation.Transactional;

/** O agendamento do job, sem banco: quando ele roda e se o Spring vai mesmo rodá-lo. */
class LimpezaTokensRenovacaoJobAgendaTest {

    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    private static Method metodoDoJob() throws NoSuchMethodException {
        return LimpezaTokensRenovacaoJob.class.getMethod("apagarFamiliasExpiradas");
    }

    @Test
    void oMetodoEstaAgendadoComOCronEOFusoDoJob() throws Exception {
        Scheduled agendamento = metodoDoJob().getAnnotation(Scheduled.class);

        assertThat(agendamento).isNotNull();
        assertThat(agendamento.cron()).isEqualTo(LimpezaTokensRenovacaoJob.CRON);
        assertThat(agendamento.zone()).isEqualTo(LimpezaTokensRenovacaoJob.FUSO);
    }

    @Test
    void rodaTodoDiaAs4hDeBrasilia() {
        CronExpression cron = CronExpression.parse(LimpezaTokensRenovacaoJob.CRON);
        ZonedDateTime dezDaManha = ZonedDateTime.of(2026, 12, 11, 10, 0, 0, 0, BRASILIA);

        ZonedDateTime proxima = cron.next(dezDaManha);
        ZonedDateTime seguinte = cron.next(proxima);

        assertThat(proxima).isEqualTo(ZonedDateTime.of(2026, 12, 12, 4, 0, 0, 0, BRASILIA));
        assertThat(seguinte).isEqualTo(proxima.plusDays(1));
    }

    @Test
    void comOServidorEmUtcContinuaSendo4hDeBrasilia() {
        // Numa VPS em UTC, sem o zone o job rodaria à 1h de Brasília. Com o zone, roda às 7h UTC.
        CronExpression cron = CronExpression.parse(LimpezaTokensRenovacaoJob.CRON);
        ZonedDateTime agoraNoServidor = ZonedDateTime.of(2026, 12, 11, 13, 0, 0, 0, ZoneId.of("UTC"));

        ZonedDateTime proxima =
                cron.next(agoraNoServidor.withZoneSameInstant(ZoneId.of(LimpezaTokensRenovacaoJob.FUSO)));

        assertThat(proxima.withZoneSameInstant(ZoneId.of("UTC")))
                .isEqualTo(ZonedDateTime.of(2026, 12, 12, 7, 0, 0, 0, ZoneId.of("UTC")));
    }

    @Test
    void usaOTransactionalDoSpring() throws Exception {
        // O do Spring é o do resto do projeto; o jakarta.transaction também funciona, mas sem as mesmas opções
        assertThat(metodoDoJob().getAnnotation(Transactional.class)).isNotNull();
    }

    @Test
    void oAgendamentoSoLigaComOAgendamentoConfig() {
        // Sem o @EnableScheduling, o @Scheduled é ignorado em silêncio: este teste pega a config apagada
        new ApplicationContextRunner()
                .run(ctx -> assertThat(ctx).doesNotHaveBean(ScheduledAnnotationBeanPostProcessor.class));

        new ApplicationContextRunner()
                .withUserConfiguration(AgendamentoConfig.class)
                .run(ctx -> assertThat(ctx).hasSingleBean(ScheduledAnnotationBeanPostProcessor.class));
    }
}
