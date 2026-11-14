package br.com.pixseguro.web;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Limitador simples de janela fixa, em memória, por chave (aqui, o IP do cliente).
 * Protege a cota da API de IA numa aplicação pública. Não substitui proteção de borda (WAF/CDN)
 * e é por instância: com várias instâncias do servidor, cada uma conta separado.
 */
public class LimitadorDeRequisicoes {

    private static final int LIMITE_DE_CHAVES = 10_000;

    private final int maximoPorJanela;
    private final long janelaMs;
    private final LongSupplier relogioMs;
    private final Map<String, long[]> janelas = new HashMap<>(); // chave -> {inicioDaJanela, contagem}

    public LimitadorDeRequisicoes(int maximoPorJanela, long janelaMs, LongSupplier relogioMs) {
        this.maximoPorJanela = maximoPorJanela;
        this.janelaMs = janelaMs;
        this.relogioMs = relogioMs;
    }

    /** @return true se a requisição pode seguir; false se a chave estourou o limite da janela atual. */
    public synchronized boolean permitir(String chave) {
        if (maximoPorJanela <= 0) {
            return true; // limite desligado
        }
        long agora = relogioMs.getAsLong();
        if (janelas.size() > LIMITE_DE_CHAVES) {
            janelas.values().removeIf(j -> agora - j[0] >= janelaMs); // evita crescer sem fim
        }
        long[] janela = janelas.get(chave);
        if (janela == null || agora - janela[0] >= janelaMs) {
            janelas.put(chave, new long[]{agora, 1});
            return true;
        }
        if (janela[1] >= maximoPorJanela) {
            return false;
        }
        janela[1]++;
        return true;
    }
}
