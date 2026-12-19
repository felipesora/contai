package br.com.contai.application.usuario.usecase;

import br.com.contai.application.categoria.usecase.CriadorCategoriasIniciais;
import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PENDENTE → APROVADO, registrando quem aprovou e quando, e cria a lista inicial de categorias (ADR 0024). Fora de
 * PENDENTE, o domínio lança 422. Aprovar acontece uma vez só por pessoa: desbloquear não passa por aqui.
 */
@Service
@Transactional
public class AprovarUsuarioUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;
    private final CriadorCategoriasIniciais criadorCategoriasIniciais;
    private final Clock clock;

    public AprovarUsuarioUseCase(
            UsuarioRepository usuarioRepository,
            AcessoAdmin acessoAdmin,
            CriadorCategoriasIniciais criadorCategoriasIniciais,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
        this.criadorCategoriasIniciais = criadorCategoriasIniciais;
        this.clock = clock;
    }

    public UsuarioDto executar(UUID idUsuario) {
        UUID idAdmin = acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.aprovar(idAdmin, clock);
        usuarioRepository.salvar(usuario);
        // Para o aprovado, não para o ADMIN logado; na mesma transação, para uma falha desfazer a aprovação
        criadorCategoriasIniciais.criarPara(usuario.getId());
        return UsuarioDto.de(usuario);
    }
}
