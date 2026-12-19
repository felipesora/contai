package br.com.contai.domain.categoria.model;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lista que cada pessoa recebe ao ser aprovada, e que depois pode mudar toda (ADR 0024). A V4 e o seed de dev
 * gravam a mesma lista em SQL; o MigrationCategoriasListaInicialTest confere que a V4 não ficou diferente.
 */
public final class CategoriasIniciais {

    public static final Map<TipoCategoria, List<String>> NOMES = mapaImutavel();

    private CategoriasIniciais() {}

    public static List<Categoria> criarPara(UUID userId, Clock clock) {
        List<Categoria> categorias = new ArrayList<>();
        NOMES.forEach(
                (tipo, nomes) -> nomes.forEach(nome -> categorias.add(Categoria.criar(userId, nome, tipo, clock))));
        return List.copyOf(categorias);
    }

    private static Map<TipoCategoria, List<String>> mapaImutavel() {
        Map<TipoCategoria, List<String>> nomes = new LinkedHashMap<>();
        nomes.put(
                TipoCategoria.DESPESA,
                List.of(
                        "Moradia",
                        "Mercado",
                        "Restaurantes e delivery",
                        "Transporte",
                        "Saúde",
                        "Educação",
                        "Lazer",
                        "Assinaturas",
                        "Compras pessoais",
                        "Impostos e taxas"));
        nomes.put(TipoCategoria.RECEITA, List.of("Salário", "Renda extra", "Rendimentos", "Presentes"));
        // LinkedHashMap, e não Map.of, para manter a ordem da tabela da ADR: despesas e depois receitas
        return Collections.unmodifiableMap(nomes);
    }
}
