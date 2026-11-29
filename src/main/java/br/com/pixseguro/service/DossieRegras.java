package br.com.pixseguro.service;

import br.com.pixseguro.web.DossieDtos.ChavePix;
import br.com.pixseguro.web.DossieDtos.Contato;
import br.com.pixseguro.web.DossieDtos.Evento;
import br.com.pixseguro.web.DossieDtos.Indicio;
import br.com.pixseguro.web.DossieDtos.Prazo;
import br.com.pixseguro.web.DossieDtos.Valor;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Partes do dossiê que são decididas por código, e não pela IA: prazo, conferência dos dados lidos
 * e texto de contestação. Assim o que sai daqui é previsível e testável.
 */
final class DossieRegras {

    static final int PRAZO_DIAS = 80;
    static final String PREENCHA = "[preencha]";
    private static final DateTimeFormatter BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    static final Map<String, String> ROTULOS = Map.of(
            "falso_parente", "Golpe do falso parente ou amigo",
            "falsa_central", "Golpe da falsa central do banco",
            "boleto_falso", "Boleto ou cobrança adulterada",
            "loja_falsa", "Loja falsa ou anúncio com preço muito baixo",
            "link_falso", "Link falso, prêmio ou cadastro a atualizar",
            "investimento", "Promessa de investimento com lucro garantido");

    private DossieRegras() {}

    static String rotulo(String tipoGolpe) {
        return ROTULOS.getOrDefault(tipoGolpe, "Golpe não identificado");
    }

    // ---- prazo ------------------------------------------------------------------------------

    static Prazo prazo(LocalDate dataPix, LocalDate hoje) {
        if (dataPix == null) {
            return new Prazo("sem_data", null, null, null,
                    "Informe a data do Pix para calcular o prazo. O limite é de " + PRAZO_DIAS
                            + " dias contados da data da transação.");
        }
        if (dataPix.isAfter(hoje)) {
            return new Prazo("data_invalida", dataPix.toString(), null, null,
                    "A data informada está no futuro. Confira a data do Pix.");
        }
        LocalDate limite = dataPix.plusDays(PRAZO_DIAS);
        long dias = ChronoUnit.DAYS.between(hoje, limite);
        if (dias < 0) {
            return new Prazo("vencido", dataPix.toString(), limite.toString(), dias,
                    "O prazo de " + PRAZO_DIAS + " dias do MED terminou em " + BR.format(limite)
                            + " para esta transação. Procure o banco mesmo assim, registre o boletim de ocorrência "
                            + "e, se quiser, busque orientação jurídica.");
        }
        if (dias == 0) {
            return new Prazo("ultimo_dia", dataPix.toString(), limite.toString(), 0L,
                    "Hoje é o último dia para contestar pelo MED. Faça isso agora, no aplicativo do banco.");
        }
        return new Prazo("dentro_do_prazo", dataPix.toString(), limite.toString(), dias,
                "Você está dentro do prazo: restam " + dias + (dias == 1 ? " dia" : " dias") + " (limite em "
                        + BR.format(limite) + "). Quanto antes contestar, maior a chance de ainda haver saldo "
                        + "para bloquear.");
    }

    // ---- conferência dos dados lidos pela IA -------------------------------------------------

    /** Minúsculas, sem acento, só letras e números: serve para comparar trechos ignorando formatação. */
    static String compacto(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "");
    }

    static boolean aparece(String dado, String transcricao) {
        String d = compacto(dado);
        return d.length() >= 3 && compacto(transcricao).contains(d);
    }

    /** Compara só a parte inteira do valor (980 em "R$ 980,00"), pois o print pode escrever de outro jeito. */
    static boolean valorAparece(String valor, String transcricao) {
        Matcher m = Pattern.compile("\\d[\\d.]*").matcher(valor == null ? "" : valor);
        if (!m.find()) {
            return false;
        }
        String inteiro = m.group().replace(".", "");
        if (inteiro.isEmpty()) {
            return false;
        }
        String semPontos = (transcricao == null ? "" : transcricao).replaceAll("(?<=\\d)\\.(?=\\d{3})", "");
        return Pattern.compile("(?<!\\d)" + Pattern.quote(inteiro) + "(?!\\d)").matcher(semPontos).find();
    }

    // ---- texto de contestação ----------------------------------------------------------------

    static String textoContestacao(String dataPix, String valorInformado, String resumo, List<Evento> linha,
                                   List<Valor> valores, List<ChavePix> chaves, List<Contato> contatos,
                                   List<Indicio> indicios) {
        StringBuilder sb = new StringBuilder();
        sb.append("Assunto: Contestação de Pix por golpe (MED)\n\n");
        sb.append("Prezados,\n\n");
        sb.append("Fui vítima de golpe e solicito a abertura do Mecanismo Especial de Devolução (MED) ")
                .append("para o Pix descrito abaixo.\n\n");
        sb.append("DADOS DA TRANSAÇÃO\n");
        sb.append("- Data do Pix: ").append(dataPix == null || dataPix.isBlank() ? PREENCHA : dataPix).append('\n');
        String valor = valorInformado != null && !valorInformado.isBlank() ? valorInformado
                : (valores.isEmpty() ? PREENCHA : valores.get(0).valor());
        sb.append("- Valor: ").append(valor).append('\n');
        sb.append("- Chave Pix / destinatário: ").append(chaves.isEmpty() ? PREENCHA : juntarChaves(chaves)).append('\n');
        sb.append("- ID da transação (E2E, no comprovante): ").append(PREENCHA).append("\n\n");
        sb.append("O QUE ACONTECEU\n");
        sb.append(resumo == null || resumo.isBlank() ? PREENCHA : resumo).append('\n');
        if (!linha.isEmpty()) {
            sb.append("\nLinha do tempo:\n");
            for (Evento e : linha) {
                sb.append("- ").append(e.quando() == null || e.quando().isBlank() ? "" : e.quando() + ": ")
                        .append(e.evento()).append('\n');
            }
        }
        if (!contatos.isEmpty()) {
            sb.append("\nContato do golpista: ");
            for (int i = 0; i < contatos.size(); i++) {
                sb.append(i == 0 ? "" : "; ").append(contatos.get(i).valor());
            }
            sb.append('\n');
        }
        if (!indicios.isEmpty()) {
            sb.append("\nIndícios de golpe na conversa:\n");
            for (Indicio i : indicios) {
                sb.append("- ").append(i.descricao()).append('\n');
            }
        }
        sb.append("\nEstou anexando os prints da conversa e o comprovante. ")
                .append("Boletim de ocorrência: ").append(PREENCHA).append(".\n\n");
        sb.append("Solicito o bloqueio dos valores que ainda estiverem disponíveis, inclusive nas contas ")
                .append("para as quais o dinheiro tenha sido transferido, e o número de protocolo deste atendimento.\n");
        return sb.toString();
    }

    private static String juntarChaves(List<ChavePix> chaves) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chaves.size(); i++) {
            ChavePix c = chaves.get(i);
            sb.append(i == 0 ? "" : "; ").append(c.chave());
            if (c.tipo() != null && !c.tipo().isBlank() && !"DESCONHECIDO".equals(c.tipo())) {
                sb.append(" (").append(c.tipo()).append(')');
            }
        }
        return sb.toString();
    }
}
