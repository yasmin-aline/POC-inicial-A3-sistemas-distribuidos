package br.com.pixseguro.web;

import br.com.pixseguro.web.Dtos.FonteDto;
import java.util.List;

/** Formato de resposta do dossiê de contestação do Pix. Nada aqui é gravado em banco ou disco. */
public final class DossieDtos {

    private DossieDtos() {}

    public record Evento(String quando, String evento) {}

    /** {@code verificado} é true quando o dado também aparece na transcrição do print (conferência automática). */
    public record Valor(String valor, String contexto, boolean verificado) {}

    public record ChavePix(String chave, String tipo, String contexto, boolean verificado) {}

    public record Contato(String valor, String contexto) {}

    public record Indicio(String descricao, String trecho, boolean verificado) {}

    /** Cada orientação cita ao menos uma fonte da base de conhecimento. */
    public record Orientacao(String titulo, String texto, List<String> fontes) {}

    /**
     * Prazo de 80 dias do MED, calculado pelo servidor (não pela IA).
     * status: sem_data, dentro_do_prazo, ultimo_dia, vencido ou data_invalida.
     */
    public record Prazo(String status, String dataPix, String limite, Long diasRestantes, String mensagem) {}

    public record DossieResponse(boolean iaDisponivel, String motor, String tipoGolpe, String tipoGolpeRotulo,
                                 String resumo, List<Evento> linhaDoTempo, List<Valor> valores,
                                 List<ChavePix> chavesPix, List<Contato> contatos, List<Indicio> indicios,
                                 Prazo prazo, List<Orientacao> orientacoes, boolean orientacoesPorIa,
                                 String textoContestacao, List<FonteDto> fontes, String textoExtraido,
                                 boolean imagemArmazenada, String aviso) {}
}
