package br.com.pixseguro.rag;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Índice de busca BM25 em memória. A base é pequena e curada, então a busca lexical é rápida,
 * gratuita, funciona sem rede e dá sempre o mesmo resultado para a mesma consulta (fácil de testar).
 */
public final class Indice {

    public record Achado(Trecho trecho, double pontos) {}

    private static final double K1 = 1.5;
    private static final double B = 0.75;

    private static final Set<String> IGNORAR = Set.of(
            "para", "com", "uma", "que", "por", "dos", "das", "nos", "nas", "mais", "como", "seu", "sua",
            "seus", "suas", "foi", "sao", "ser", "ter", "esta", "isso", "esse", "essa", "num", "pelo",
            "pela", "ele", "ela", "voce", "meu", "minha", "nao", "pra", "mas", "tem", "vai", "uns",
            "umas", "aos", "ate", "quando", "onde", "tambem", "sobre", "entre", "depois", "ainda");

    private final List<Trecho> trechos;
    private final List<Map<String, Integer>> frequencias = new ArrayList<>();
    private final int[] tamanhos;
    private final Map<String, Integer> docsComTermo = new HashMap<>();
    private final double mediaTamanho;

    public Indice(List<Trecho> trechos) {
        this.trechos = List.copyOf(trechos);
        this.tamanhos = new int[this.trechos.size()];
        long soma = 0;
        for (int i = 0; i < this.trechos.size(); i++) {
            Trecho t = this.trechos.get(i);
            // O título e as palavras extras entram duas vezes: pesam mais que o corpo do texto.
            String texto = t.titulo() + " " + t.titulo() + " " + t.texto() + " "
                    + (t.palavras() == null ? "" : t.palavras() + " " + t.palavras());
            List<String> termos = tokenizar(texto);
            Map<String, Integer> freq = new HashMap<>();
            for (String termo : termos) {
                freq.merge(termo, 1, Integer::sum);
            }
            frequencias.add(freq);
            tamanhos[i] = termos.size();
            soma += termos.size();
            for (String termo : freq.keySet()) {
                docsComTermo.merge(termo, 1, Integer::sum);
            }
        }
        this.mediaTamanho = this.trechos.isEmpty() ? 1 : Math.max(1, (double) soma / this.trechos.size());
    }

    /** Devolve até {@code k} trechos com pontuação maior que zero, do mais ao menos relevante. */
    public List<Achado> buscar(String consulta, int k, Set<String> categorias) {
        Set<String> termosConsulta = new HashSet<>(tokenizar(consulta == null ? "" : consulta));
        List<Achado> achados = new ArrayList<>();
        int n = trechos.size();
        for (int i = 0; i < n; i++) {
            Trecho t = trechos.get(i);
            if (categorias != null && !categorias.isEmpty() && !categorias.contains(t.categoria())) {
                continue;
            }
            double pontos = 0;
            for (String termo : termosConsulta) {
                Integer f = frequencias.get(i).get(termo);
                if (f == null) {
                    continue;
                }
                int df = docsComTermo.getOrDefault(termo, 0);
                double idf = Math.log(1 + (n - df + 0.5) / (df + 0.5));
                double norm = f * (K1 + 1) / (f + K1 * (1 - B + B * tamanhos[i] / mediaTamanho));
                pontos += idf * norm;
            }
            if (pontos > 0) {
                achados.add(new Achado(t, pontos));
            }
        }
        achados.sort(Comparator.comparingDouble(Achado::pontos).reversed()
                .thenComparing(a -> a.trecho().id()));
        return achados.size() <= k ? achados : new ArrayList<>(achados.subList(0, Math.max(0, k)));
    }

    /** Minúsculas, sem acento, só letras e números, sem palavras muito comuns e com plural simplificado. */
    static List<String> tokenizar(String texto) {
        String limpo = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
        List<String> termos = new ArrayList<>();
        for (String parte : limpo.split("[^a-z0-9]+")) {
            if (parte.length() < 3 || IGNORAR.contains(parte)) {
                continue;
            }
            if (parte.length() > 4 && parte.endsWith("s")) {
                parte = parte.substring(0, parte.length() - 1);
            }
            termos.add(parte);
        }
        return termos;
    }
}
