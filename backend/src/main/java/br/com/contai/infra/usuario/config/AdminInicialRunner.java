package br.com.contai.infra.usuario.config;

import br.com.contai.application.usuario.usecase.CriarAdminInicialUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminInicialRunner implements ApplicationRunner {

    private final CriarAdminInicialUseCase criarAdminInicial;
    private final String email;
    private final String senhaInicial;

    public AdminInicialRunner(
            CriarAdminInicialUseCase criarAdminInicial,
            @Value("${contai.admin.email:}") String email,
            @Value("${contai.admin.senha-inicial:}") String senhaInicial) {
        this.criarAdminInicial = criarAdminInicial;
        this.email = email;
        this.senhaInicial = senhaInicial;
    }

    /** Se o caso de uso lançar IllegalStateException, a aplicação não sobe, como pede o ADR 0018. */
    @Override
    public void run(ApplicationArguments args) {
        criarAdminInicial.executar(email, senhaInicial);
    }
}
