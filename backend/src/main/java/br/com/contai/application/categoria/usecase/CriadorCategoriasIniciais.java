package br.com.contai.application.categoria.usecase;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.CategoriasIniciais;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Grava a lista inicial de categorias (ADR 0024) para o usuário recém-aprovado ou para o primeiro ADMIN.
 *
 * <p>Recebe o {@code userId} em vez de usar o {@code CurrentUser}: na aprovação quem está logado é o ADMIN, e na
 * criação do primeiro ADMIN não há ninguém logado. Não abre transação própria: roda na de quem chama, para que
 * uma falha aqui desfaça também a aprovação. O usuário precisa estar salvo antes, por causa da chave estrangeira.
 */
@Component
public class CriadorCategoriasIniciais {

    private final CategoriaRepository categoriaRepository;
    private final Clock clock;

    public CriadorCategoriasIniciais(CategoriaRepository categoriaRepository, Clock clock) {
        this.categoriaRepository = categoriaRepository;
        this.clock = clock;
    }

    public void criarPara(UUID userId) {
        for (Categoria categoria : CategoriasIniciais.criarPara(userId, clock)) {
            categoriaRepository.salvar(categoria);
        }
    }
}
