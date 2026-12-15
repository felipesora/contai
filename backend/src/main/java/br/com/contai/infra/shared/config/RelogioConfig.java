package br.com.contai.infra.shared.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio da aplicação. As classes recebem um Clock em vez de chamar Instant.now() direto, para os
 * testes poderem controlar o tempo (RelogioAjustavel). Em UTC: o banco guarda TIMESTAMPTZ.
 */
@Configuration(proxyBeanMethods = false)
public class RelogioConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
