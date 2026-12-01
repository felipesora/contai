package br.com.contai.infra.shared;

import br.com.contai.application.shared.CurrentUser;
import io.quarkus.arc.profile.IfBuildProfile;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;

@ApplicationScoped
@IfBuildProfile(anyOf = {"dev", "test"})
public class CurrentUserFixo implements CurrentUser {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Override
    public UUID id() {
        return ID;
    }
}
