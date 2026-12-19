package br.com.contai.domain.shared.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DiasUteisTest {

    // Uma linha por linha da tabela de regras da ADR 0025: receita, despesa e dia de banco
    @ParameterizedTest(name = "{0} ({1}): receita={2}, despesa={3}, banco={4}")
    @CsvSource({
        "2026-12-16, quarta comum,              true,  true,  true",
        "2026-12-18, sexta comum,               true,  true,  true",
        "2026-12-19, sábado,                    true,  false, false",
        "2026-12-20, domingo,                   false, false, false",
        "2026-12-25, Natal numa sexta,          false, false, false",
        "2026-04-03, Sexta-feira Santa,         false, false, false",
        "2026-02-16, segunda de Carnaval,       true,  false, false",
        "2026-02-17, terça de Carnaval,         true,  false, false",
        "2026-06-04, Corpus Christi,            true,  false, false",
        "2026-02-18, Quarta-feira de Cinzas,    true,  true,  true",
        "2026-12-24, véspera de Natal,          true,  true,  true",
        "2026-12-31, véspera de Ano-Novo,       true,  true,  true",
        "2027-05-01, sábado que é feriado,      false, false, false"
    })
    void segueATabelaDeRegras(LocalDate data, String descricao, boolean receita, boolean despesa, boolean banco) {
        assertThat(DiasUteis.contaComoDiaUtil(data, TipoMovimento.RECEITA)).isEqualTo(receita);
        assertThat(DiasUteis.contaComoDiaUtil(data, TipoMovimento.DESPESA)).isEqualTo(despesa);
        assertThat(DiasUteis.isDiaDeBanco(data)).isEqualTo(banco);
    }

    @ParameterizedTest(name = "Carnaval {0} e {1}, Corpus Christi {2}")
    @CsvSource({
        "2026-02-16, 2026-02-17, 2026-06-04",
        "2027-02-08, 2027-02-09, 2027-05-27",
        "2028-02-28, 2028-02-29, 2028-06-15",
        "2030-03-04, 2030-03-05, 2030-06-20",
        "2038-03-08, 2038-03-09, 2038-06-24"
    })
    void carnavalECorpusChristiSaoSemBancoMasContamParaReceita(
            LocalDate segundaCarnaval, LocalDate tercaCarnaval, LocalDate corpusChristi) {
        for (LocalDate data : new LocalDate[] {segundaCarnaval, tercaCarnaval, corpusChristi}) {
            assertThat(DiasUteis.isDiaDeBanco(data)).as("banco em %s", data).isFalse();
            assertThat(DiasUteis.contaComoDiaUtil(data, TipoMovimento.DESPESA))
                    .as("despesa em %s", data)
                    .isFalse();
            assertThat(DiasUteis.contaComoDiaUtil(data, TipoMovimento.RECEITA))
                    .as("receita em %s", data)
                    .isTrue();
        }
        assertThat(DiasUteis.isDiaDeBanco(tercaCarnaval.plusDays(1)))
                .as("Quarta-feira de Cinzas")
                .isTrue();
    }
}
