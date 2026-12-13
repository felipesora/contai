package br.com.contai.api.usuario;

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

    public AdminUsuarioController(
            ListarUsuariosUseCase listar,
            AprovarUsuarioUseCase aprovar,
            RecusarUsuarioUseCase recusar,
            BloquearUsuarioUseCase bloquear,
            DesbloquearUsuarioUseCase desbloquear,
            LiberarLoginUseCase liberarLogin) {
        this.listar = listar;
        this.aprovar = aprovar;
        this.recusar = recusar;
        this.bloquear = bloquear;
        this.desbloquear = desbloquear;
        this.liberarLogin = liberarLogin;
    }

    @GetMapping
    public List<UsuarioDto> listar(@RequestParam(required = false) Situacao situacao) {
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
}
