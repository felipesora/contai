package br.com.contai.api.usuario;

import br.com.contai.application.usuario.dto.SenhaTemporariaDto;
import br.com.contai.application.usuario.dto.UsuarioAdminDto;
import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.application.usuario.usecase.*;
import br.com.contai.domain.usuario.model.Situacao;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/usuarios")
public class AdminUsuarioController {

    private final ListarUsuariosUseCase listar;
    private final AprovarUsuarioUseCase aprovar;
    private final RecusarUsuarioUseCase recusar;
    private final BloquearUsuarioUseCase bloquear;
    private final DesbloquearUsuarioUseCase desbloquear;
    private final LiberarLoginUseCase liberarLogin;
    private final GerarSenhaTemporariaUseCase gerarSenhaTemporaria;
    private final PromoverAAdminUseCase promoverAAdmin;

    public AdminUsuarioController(
            ListarUsuariosUseCase listar,
            AprovarUsuarioUseCase aprovar,
            RecusarUsuarioUseCase recusar,
            BloquearUsuarioUseCase bloquear,
            DesbloquearUsuarioUseCase desbloquear,
            LiberarLoginUseCase liberarLogin,
            GerarSenhaTemporariaUseCase gerarSenhaTemporaria,
            PromoverAAdminUseCase promoverAAdmin) {
        this.listar = listar;
        this.aprovar = aprovar;
        this.recusar = recusar;
        this.bloquear = bloquear;
        this.desbloquear = desbloquear;
        this.liberarLogin = liberarLogin;
        this.gerarSenhaTemporaria = gerarSenhaTemporaria;
        this.promoverAAdmin = promoverAAdmin;
    }

    @GetMapping
    public List<UsuarioAdminDto> listar(@RequestParam(required = false) Situacao situacao) {
        return listar.executar(situacao);
    }

    @PostMapping("/{id}/aprovar")
    public UsuarioDto aprovar(@PathVariable UUID id) {
        return aprovar.executar(id);
    }

    @PostMapping("/{id}/recusar")
    public UsuarioDto recusar(@PathVariable UUID id) {
        return recusar.executar(id);
    }

    @PostMapping("/{id}/bloquear")
    public UsuarioDto bloquear(@PathVariable UUID id) {
        return bloquear.executar(id);
    }

    @PostMapping("/{id}/desbloquear")
    public UsuarioDto desbloquear(@PathVariable UUID id) {
        return desbloquear.executar(id);
    }

    @PostMapping("/{id}/liberar-login")
    public UsuarioDto liberarLogin(@PathVariable UUID id) {
        return liberarLogin.executar(id);
    }

    @PostMapping("/{id}/senha-temporaria")
    public SenhaTemporariaDto gerarSenhaTemporaria(@PathVariable UUID id) {
        return gerarSenhaTemporaria.executar(id);
    }

    @PostMapping("/{id}/promover")
    public UsuarioDto promover(@PathVariable UUID id) {
        return promoverAAdmin.executar(id);
    }
}
