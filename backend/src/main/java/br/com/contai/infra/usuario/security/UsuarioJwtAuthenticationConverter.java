package br.com.contai.infra.usuario.security;

import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Transforma um JWT válido em usuário autenticado consultando o banco (ADR 0018): o usuário precisa
 * existir, não pode estar BLOQUEADO e o "ver" do token tem que bater com o versaoToken. Assim, bloquear
 * ou trocar a senha derruba sessões na hora. O papel e a situação vêm do banco, nunca do token.
 *
 * <p>Registrado como @Bean no SecurityConfig, e não como @Component: o @WebMvcTest carrega todo
 * Converter anotado, e este precisa do banco.
 */
public class UsuarioJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String SITUACAO = "SITUACAO_";
    public static final String SENHA_TEMPORARIA = "SENHA_TEMPORARIA";

    private final UsuarioRepository usuarioRepository;

    public UsuarioJwtAuthenticationConverter(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Usuario usuario = usuarioRepository.buscarPorId(idDo(jwt)).orElseThrow(this::invalido);

        Number ver = jwt.getClaim(EmissorAccessTokenJwt.CLAIM_VERSAO_TOKEN);
        if (ver == null || ver.intValue() != usuario.getVersaoToken() || usuario.getSituacao() == Situacao.BLOQUEADO) {
            throw invalido();
        }

        List<GrantedAuthority> permissoes = new ArrayList<>();
        permissoes.add(new SimpleGrantedAuthority("ROLE_" + usuario.getPapel()));
        permissoes.add(new SimpleGrantedAuthority(SITUACAO + usuario.getSituacao()));
        if (usuario.isSenhaTemporaria()) {
            permissoes.add(new SimpleGrantedAuthority(SENHA_TEMPORARIA));
        }
        // O "name" da Authentication é o id do usuário: o JwtCurrentUser lê dali
        return new JwtAuthenticationToken(jwt, permissoes, usuario.getId().toString());
    }

    private UUID idDo(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw invalido();
        }
    }

    private InvalidBearerTokenException invalido() {
        return new InvalidBearerTokenException("Sessão inválida.");
    }
}
