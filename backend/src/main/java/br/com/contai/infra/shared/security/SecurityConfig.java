package br.com.contai.infra.shared.security;

import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.usuario.security.CookieBearerTokenResolver;
import br.com.contai.infra.usuario.security.UsuarioJwtAuthenticationConverter;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            CookieBearerTokenResolver tokenResolver,
            UsuarioRepository usuarioRepository,
            AuthenticationEntryPoint entryPoint,
            AccessDeniedHandler accessDeniedHandler)
            throws Exception {

        http.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Configuração para SPA: cookie XSRF-TOKEN legível pelo JS; o React devolve no header X-XSRF-TOKEN
                .csrf(csrf -> csrf.spa())
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable()) // o logout é o nosso endpoint, não o do Spring
                .oauth2ResourceServer(o -> o.bearerTokenResolver(tokenResolver)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                new UsuarioJwtAuthenticationConverter(usuarioRepository)))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(a -> a.requestMatchers(
                                "/actuator/health", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/cadastro",
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/logout")
                        .permitAll()
                        // Respondem a PENDENTE, RECUSADO e a quem está com senha temporária
                        .requestMatchers(HttpMethod.GET, "/api/auth/me")
                        .authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/auth/trocar-senha", "/api/auth/solicitar-acesso")
                        .authenticated()
                        .requestMatchers("/api/admin/**")
                        .access(acessoCompleto(true))
                        .anyRequest()
                        .access(acessoCompleto(false)));

        return http.build();
    }

    /** APROVADO e sem senha temporária; com exigirAdmin, também ADMIN. */
    private static AuthorizationManager<RequestAuthorizationContext> acessoCompleto(boolean exigirAdmin) {
        return (autenticacao, contexto) -> {
            Authentication a = autenticacao.get();
            if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) {
                return new AuthorizationDecision(false); // anônimo → entry point → 401
            }
            Set<String> p = AuthorityUtils.authorityListToSet(a.getAuthorities());
            boolean ok = p.contains(UsuarioJwtAuthenticationConverter.SITUACAO + "APROVADO")
                    && !p.contains(UsuarioJwtAuthenticationConverter.SENHA_TEMPORARIA)
                    && (!exigirAdmin || p.contains("ROLE_ADMIN"));
            return new AuthorizationDecision(ok);
        };
    }
}
