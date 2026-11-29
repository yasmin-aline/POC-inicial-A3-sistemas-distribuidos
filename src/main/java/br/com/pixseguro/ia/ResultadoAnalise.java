package br.com.pixseguro.ia;

import br.com.pixseguro.domain.Risco;
import java.util.List;

/** {@code fontes} são ids de trechos da base de conhecimento usados na orientação (vazio se nenhum). */
public record ResultadoAnalise(Risco risco, int pontuacao, List<String> sinais, String dica, String motor,
                               List<String> fontes) {}
