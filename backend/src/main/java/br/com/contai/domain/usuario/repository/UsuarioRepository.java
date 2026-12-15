package br.com.contai.domain.usuario.repository;

import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de persistência de usuários; a implementação fica na infra.
 *
 * <p>Exceção à regra de filtrar por usuário atual: a tabela usuario é o próprio usuário, e o login
 * precisa encontrá-lo antes de saber quem está logado.
 */
public interface UsuarioRepository {

    /** Todos os usuários, do cadastro mais antigo para o mais recente. Usado na tela do ADMIN. */
    List<Usuario> listarTodos();

    /** Usuários na situação informada, do cadastro mais antigo para o mais recente. */
    List<Usuario> listarPorSituacao(Situacao situacao);

    Optional<Usuario> buscarPorId(UUID id);

    /** Compara o e-mail sem diferenciar maiúsculas de minúsculas. */
    Optional<Usuario> buscarPorEmail(String email);

    /** Compara o e-mail sem diferenciar maiúsculas de minúsculas. */
    boolean existePorEmail(String email);

    /** Usado na inicialização: se não há nenhum ADMIN, o primeiro é criado pelas variáveis de ambiente. */
    boolean existeAdmin();

    /** Cria o usuário, se ainda não existe, ou atualiza todos os campos. */
    void salvar(Usuario usuario);
}
