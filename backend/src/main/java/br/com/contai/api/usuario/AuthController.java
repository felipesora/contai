package br.com.contai.api.usuario;

import br.com.contai.api.usuario.dto.CadastroRequest;
import br.com.contai.api.usuario.dto.LoginRequest;
import br.com.contai.api.usuario.dto.TrocarSenhaRequest;
import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.application.usuario.exception.SessaoInvalidaException;
import br.com.contai.application.usuario.usecase.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final CadastrarUseCase cadastrar;
    private final EntrarUseCase entrar;
    private final RenovarSessaoUseCase renovar;
    private final SairUseCase sair;
    private final TrocarSenhaUseCase trocarSenha;
    private final SolicitarAcessoNovamenteUseCase solicitarAcesso;
    private final BuscarUsuarioAtualUseCase buscarAtual;
    private final CookiesSessao cookies;

    public AuthController(
            CadastrarUseCase cadastrar,
            EntrarUseCase entrar,
            RenovarSessaoUseCase renovar,
            SairUseCase sair,
            TrocarSenhaUseCase trocarSenha,
            SolicitarAcessoNovamenteUseCase solicitarAcesso,
            BuscarUsuarioAtualUseCase buscarAtual,
            CookiesSessao cookies) {
        this.cadastrar = cadastrar;
        this.entrar = entrar;
        this.renovar = renovar;
        this.sair = sair;
        this.trocarSenha = trocarSenha;
        this.solicitarAcesso = solicitarAcesso;
        this.buscarAtual = buscarAtual;
        this.cookies = cookies;
    }

    /** Força a criação do cookie XSRF-TOKEN. O React chama ao abrir, antes do login. */
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken token) {
        token.getToken(); // o token é "deferred": só vira cookie quando alguém lê
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto cadastro(@Valid @RequestBody CadastroRequest request) {
        return cadastrar.executar(request.nome(), request.email(), request.senha());
    }

    @PostMapping("/login")
    public UsuarioDto login(@Valid @RequestBody LoginRequest req, HttpServletResponse response) {
        return abrir(entrar.executar(req.email(), req.senha()), response);
    }

    @PostMapping("/refresh")
    public UsuarioDto refresh(
            @CookieValue(name = CookiesSessao.REFRESH, required = false) String refreshToken,
            HttpServletResponse response) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new SessaoInvalidaException();
        }
        return abrir(renovar.executar(refreshToken), response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = CookiesSessao.REFRESH, required = false) String refreshToken,
            HttpServletResponse response) {
        sair.executar(refreshToken);
        cookies.apagar(response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/trocar-senha")
    public UsuarioDto trocarSenha(@Valid @RequestBody TrocarSenhaRequest req, HttpServletResponse response) {
        // Trocar a senha incrementa o versaoToken; o caso de uso já devolve uma sessão nova
        return abrir(trocarSenha.executar(req.senhaAtual(), req.novaSenha()), response);
    }

    @PostMapping("/solicitar-acesso")
    public UsuarioDto solicitarAcesso() {
        return solicitarAcesso.executar();
    }

    @GetMapping("/me")
    public UsuarioDto me() {
        return buscarAtual.executar();
    }

    /** Os tokens vão só para os cookies HttpOnly; o corpo leva apenas o usuário. */
    private UsuarioDto abrir(SessaoDto sessao, HttpServletResponse response) {
        cookies.gravar(response, sessao.accessToken(), sessao.refreshToken());
        return sessao.usuario();
    }
}
