package br.com.contai.application.usuario.usecase;

import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório em memória para os testes dos casos de uso. Guarda e devolve cópias, como um banco:
 * alterar um usuário sem chamar salvar não muda o que está guardado.
 */
class UsuarioRepositoryEmMemoria implements UsuarioRepository {

    private final Map<UUID, Usuario> porId = new LinkedHashMap<>();

    @Override
    public List<Usuario> listarTodos() {
        return porId.values().stream()
                .sorted(Comparator.comparing(Usuario::getCriadoEm))
                .map(UsuarioRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public List<Usuario> listarPorSituacao(Situacao situacao) {
        return listarTodos().stream().filter(u -> u.getSituacao() == situacao).toList();
    }

    @Override
    public Optional<Usuario> buscarPorId(UUID id) {
        return Optional.ofNullable(porId.get(id)).map(UsuarioRepositoryEmMemoria::copiar);
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        return porId.values().stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(email))
                .findFirst()
                .map(UsuarioRepositoryEmMemoria::copiar);
    }

    @Override
    public boolean existePorEmail(String email) {
        return buscarPorEmail(email).isPresent();
    }

    @Override
    public boolean existeAdmin() {
        return porId.values().stream().anyMatch(u -> u.getPapel() == Papel.ADMIN);
    }

    @Override
    public void salvar(Usuario usuario) {
        porId.put(usuario.getId(), copiar(usuario));
    }

    private static Usuario copiar(Usuario u) {
        return Usuario.reconstituir(
                u.getId(),
                u.getEmail(),
                u.getNome(),
                u.getHashSenha(),
                u.isSenhaTemporaria(),
                u.getTentativasFalhas(),
                u.getBloqueadoAte(),
                u.getPapel(),
                u.getSituacao(),
                u.getVersaoToken(),
                u.getAprovadoEm(),
                u.getAprovadoPor(),
                u.getCriadoEm());
    }
}
