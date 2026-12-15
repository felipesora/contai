package br.com.contai.infra.usuario.persistence;

import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela usuario. Só o UsuarioRepositoryAdapter usa: o resto da aplicação vê o domínio. */
interface UsuarioJpaRepository extends JpaRepository<UsuarioEntity, UUID> {

    List<UsuarioEntity> findAllByOrderByCriadoEmAsc();

    List<UsuarioEntity> findBySituacaoOrderByCriadoEmAsc(Situacao situacao);

    // lower() dos dois lados para usar o índice usuario_email_lower_key; o IgnoreCase do Spring Data gera upper()
    @Query("select u from UsuarioEntity u where lower(u.email) = lower(:email)")
    Optional<UsuarioEntity> buscarPorEmail(@Param("email") String email);

    @Query("select count(u) > 0 from UsuarioEntity u where lower(u.email) = lower(:email)")
    boolean existePorEmail(@Param("email") String email);

    boolean existsByPapel(Papel papel);
}
