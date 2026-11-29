package br.com.pixseguro.service;

import br.com.pixseguro.domain.ProximoPasso;
import br.com.pixseguro.ia.AnalisadorGemini;
import br.com.pixseguro.ia.AnalisadorPorRegras;
import br.com.pixseguro.ia.IaIndisponivelException;
import br.com.pixseguro.ia.ResultadoAnalise;
import br.com.pixseguro.rag.BaseConhecimento;
import br.com.pixseguro.rag.Trecho;
import br.com.pixseguro.web.Dtos.FonteDto;
import java.util.List;
import java.util.Set;
import br.com.pixseguro.web.Dtos.AnaliseMensagemResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Ramo "Recebi uma mensagem": análise por Gemini, com fallback local determinístico. */
@Service
public class AnaliseMensagemService {

    private final AnalisadorPorRegras regras;
    private final AnalisadorGemini gemini;
    private final BaseConhecimento base;
    private final boolean simularIndisponivel;

    public AnaliseMensagemService(AnalisadorPorRegras regras, AnalisadorGemini gemini, BaseConhecimento base,
                                  @Value("${pixseguro.ia.simular-indisponivel:false}") boolean simularIndisponivel) {
        this.regras = regras;
        this.gemini = gemini;
        this.base = base;
        this.simularIndisponivel = simularIndisponivel;
    }

    public AnaliseMensagemResponse analisar(String texto) {
        if (gemini.habilitado() && !simularIndisponivel) {
            try {
                return resposta(gemini.analisar(texto), true, null, texto);
            } catch (IaIndisponivelException e) {
                return resposta(regras.analisar(texto), false,
                        "Gemini indisponível; análise local por regras foi usada como alternativa.", texto);
            }
        }

        ResultadoAnalise local = regras.analisar(texto);
        String aviso = simularIndisponivel
                ? "Gemini indisponível; análise local por regras foi usada como alternativa."
                : "Análise feita pelo motor de regras local. Configure GEMINI_API_KEY para habilitar o Gemini.";
        return resposta(local, false, aviso, texto);
    }

    private AnaliseMensagemResponse resposta(ResultadoAnalise resultado, boolean iaDisponivel, String aviso,
                                             String texto) {
        return new AnaliseMensagemResponse(iaDisponivel, resultado.motor(), resultado.risco(),
                resultado.pontuacao(), resultado.sinais(), resultado.dica(),
                ProximoPasso.paraRisco(resultado.risco()), aviso, fontes(resultado, texto));
    }

    /** Fontes citadas pela IA; sem IA (ou sem citação), as tipologias de golpe mais parecidas com o texto. */
    private List<FonteDto> fontes(ResultadoAnalise resultado, String texto) {
        List<Trecho> trechos = resultado.fontes().stream().map(base::porId)
                .filter(java.util.Objects::nonNull).toList();
        if (trechos.isEmpty() && resultado.risco() != br.com.pixseguro.domain.Risco.BAIXO) {
            trechos = base.buscar(texto, 2, Set.of("golpe"));
        }
        return trechos.stream().map(AnaliseMensagemService::paraDto).toList();
    }

    static FonteDto paraDto(Trecho t) {
        return new FonteDto(t.id(), t.titulo(), t.fonte(), t.url() == null ? "" : t.url(), t.oficial());
    }
}
