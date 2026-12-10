package br.com.contai.infra.shared.security;

import br.com.contai.application.shared.port.CurrentUser;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Usuário fixo enquanto o login não existe. Só é criado nos perfis dev e test. */
@Component
@Profile({"dev", "test"})
public class CurrentUserFixo implements CurrentUser {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Override
    public UUID id() {
        return ID;
    }
}
