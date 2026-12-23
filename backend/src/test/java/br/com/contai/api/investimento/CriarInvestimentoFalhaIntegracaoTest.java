package br.com.contai.api.investimento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Uma queda no meio do cadastro com aplicação, depois de o produto e as duas linhas já terem ido para o banco. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CriarInvestimentoFalhaIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    @Autowired
    Calendario calendario;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoSpyBean
    RecalculadorSaldoInicial recalculador;

    @Test
    void falhaNaTransferenciaNaoDeixaProdutoPelaMetade() {
        ApiFinanceira api = new ApiFinanceira(mvc);
        UsuarioLogado a = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock).usuarioA();
        UUID nubank = api.conta(a, "1000.00");
        // Recalcula a conta de verdade, o que manda os INSERTs para o banco, e cai ao recalcular o produto
        doCallRealMethod()
                .doThrow(new IllegalStateException("Falha simulada"))
                .when(recalculador)
                .recalcular(any());

        assertThat(api.escreverInvestimento(a, HttpMethod.POST, "", """
                {"nome":"CDB","tipo":"CDB",
                 "aplicacao":{"contaId":"%s","valor":"500.00","data":"%s"}}""".formatted(nubank, calendario.hoje())))
                .hasStatus(500);

        assertThat(api.listarInvestimentos(a, false))
                .bodyJson()
                .extractingPath("$.produtos.length()")
                .isEqualTo(0);
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("1000.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM lancamento WHERE conta_id = ?", Integer.class, nubank))
                .isEqualTo(1);
    }
}
