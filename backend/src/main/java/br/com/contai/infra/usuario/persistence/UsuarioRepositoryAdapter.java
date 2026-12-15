package br.com.contai.infra.usuario.persistence;

import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Implementa a porta do domínio com Spring Data, convertendo entre Usuario e UsuarioEntity. */
@Repository
public class UsuarioRepositoryAdapter implements UsuarioRepository {

    private final UsuarioJpaRepository jpa;

    UsuarioRepositoryAdapter(UsuarioJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Usuario> listarTodos() {
        return jpa.findAllByOrderByCriadoEmAsc().stream()
                .map(UsuarioEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Usuario> listarPorSituacao(Situacao situacao) {
        return jpa.findBySituacaoOrderByCriadoEmAsc(situacao).stream()
                .map(UsuarioEntity::paraDominio)
                .toList();
    }

    @Override
    public Optional<Usuario> buscarPorId(UUID id) {
        return jpa.findById(id).map(UsuarioEntity::paraDominio);
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        return jpa.buscarPorEmail(email).map(UsuarioEntity::paraDominio);
    }

    @Override
    public boolean existePorEmail(String email) {
        return jpa.existePorEmail(email);
    }

    @Override
    public boolean existeAdmin() {
        return jpa.existsByPapel(Papel.ADMIN);
    }

    @Override
    public void salvar(Usuario usuario) {
        jpa.save(UsuarioEntity.de(usuario));
    }
}
