package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes do TokenRenovacaoRepositoryAdapter que não podem rodar dentro da transação desfeita do
 * DataJpaTest: aqui cada teste controla as próprias transações (NOT_SUPPORTED na classe).
 *
 * <p>Atenção: o que um teste daqui gravar fica no banco do container, porque não há rollback no fim.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TokenRenovacaoRepositoryAdapter.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TokenRenovacaoRepositoryAdapterSemTransacaoTest {

    @Autowired
    TokenRenovacaoRepository repository;

    @Test
    void buscarPorHashParaRenovarForaDeTransacaoEErro() {
        // Fora de transação a trava seria solta logo depois do SELECT: melhor falhar do que não proteger
        assertThatThrownBy(() -> repository.buscarPorHashParaRenovar(TokenRenovacao.hashDe("qualquer")))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
