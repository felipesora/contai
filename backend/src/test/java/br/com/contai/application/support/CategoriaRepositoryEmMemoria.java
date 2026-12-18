package br.com.contai.application.support;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Guarda e devolve cópias, como um banco: alterar uma categoria sem chamar salvar não muda o que está guardado.
 * Não tem o índice único da V4: quem impede nome repetido aqui é o caso de uso, que é o que os testes conferem.
 */
public class CategoriaRepositoryEmMemoria implements CategoriaRepository {

    private final Map<UUID, Categoria> porId = new LinkedHashMap<>();

    @Override
    public Optional<Categoria> buscarPorId(UUID id, UUID userId) {
        return Optional.ofNullable(porId.get(id))
                .filter(c -> c.getUserId().equals(userId))
                .map(CategoriaRepositoryEmMemoria::copiar);
    }

    @Override
    public Optional<Categoria> buscarPorNome(UUID userId, TipoCategoria tipo, String nome) {
        return porId.values().stream()
                .filter(c -> c.getUserId().equals(userId)
                        && c.getTipo() == tipo
                        && minusculo(c.getNome()).equals(minusculo(nome)))
                .findFirst()
                .map(CategoriaRepositoryEmMemoria::copiar);
    }

    @Override
    public List<Categoria> listarAtivas(UUID userId) {
        return listar(userId, false);
    }

    @Override
    public List<Categoria> listarArquivadas(UUID userId) {
        return listar(userId, true);
    }

    private List<Categoria> listar(UUID userId, boolean arquivadas) {
        return porId.values().stream()
                .filter(c -> c.getUserId().equals(userId) && c.isArquivada() == arquivadas)
                .sorted(Comparator.comparing((Categoria c) -> c.getTipo().name())
                        .thenComparing(Categoria::getNome))
                .map(CategoriaRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public List<Categoria> buscarPorIds(Collection<UUID> ids, UUID userId) {
        return porId.values().stream()
                .filter(c -> ids.contains(c.getId()) && c.getUserId().equals(userId))
                .map(CategoriaRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public void salvar(Categoria categoria) {
        porId.put(categoria.getId(), copiar(categoria));
    }

    @Override
    public void excluir(Categoria categoria) {
        porId.remove(categoria.getId());
    }

    /** O que está guardado, sem filtro de usuário: só para as verificações dos testes. */
    public Optional<Categoria> guardada(UUID id) {
        return Optional.ofNullable(porId.get(id)).map(CategoriaRepositoryEmMemoria::copiar);
    }

    /** Todas as categorias guardadas, de qualquer usuário: só para as verificações dos testes. */
    public List<Categoria> guardadas() {
        return porId.values().stream().map(CategoriaRepositoryEmMemoria::copiar).toList();
    }

    private static String minusculo(String texto) {
        return texto.toLowerCase(Locale.ROOT);
    }

    private static Categoria copiar(Categoria c) {
        return Categoria.reconstituir(
                c.getId(), c.getUserId(), c.getNome(), c.getTipo(), c.isArquivada(), c.getCriadoEm());
    }
}
