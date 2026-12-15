package br.com.contai.infra.shared.security;

import br.com.contai.application.shared.port.CurrentUser;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class JwtCurrentUser implements CurrentUser {

    @Override
    public UUID id() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (!(a instanceof JwtAuthenticationToken)) {
            // Só acontece se uma rota pública chamar algo que depende do usuário logado: é bug, não 401
            throw new IllegalStateException("Nenhum usuário autenticado nesta requisição.");
        }
        return UUID.fromString(a.getName());
    }
}
