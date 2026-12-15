package br.com.contai.infra.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga os @Scheduled da aplicação. Sem isto eles são ignorados em silêncio, sem erro nenhum. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class AgendamentoConfig {}
