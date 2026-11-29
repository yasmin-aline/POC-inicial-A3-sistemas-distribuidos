package br.com.pixseguro.service;

import br.com.pixseguro.domain.ProximoPasso;
import br.com.pixseguro.ia.AnalisadorGemini;
import br.com.pixseguro.ia.IaIndisponivelException;
import br.com.pixseguro.ia.ResultadoAnalise;
import br.com.pixseguro.ia.ResultadoImagem;
import br.com.pixseguro.rag.BaseConhecimento;
import br.com.pixseguro.web.Dtos.AnaliseImagemResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Ramo "Enviei um print da conversa": a IA lê a imagem e diz se parece golpe.
 *
 * <p>Privacidade: o arquivo só vive em memória durante a requisição. Este serviço não depende de
 * nenhum repositório, não grava em disco e não registra o conteúdo em log.
 */
@Service
public class AnaliseImagemService {

    public static final long TAMANHO_MAXIMO_BYTES = 5L * 1024 * 1024;

    private final AnalisadorGemini gemini;
    private final BaseConhecimento base;
    private final boolean simularIndisponivel;

    public AnaliseImagemService(AnalisadorGemini gemini, BaseConhecimento base,
                                @Value("${pixseguro.ia.simular-indisponivel:false}") boolean simularIndisponivel) {
        this.gemini = gemini;
        this.base = base;
        this.simularIndisponivel = simularIndisponivel;
    }

    public AnaliseImagemResponse analisar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new IllegalArgumentException("Envie uma imagem no campo 'imagem'.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "A imagem deve ter no máximo 5 MB.");
        }
        byte[] bytes;
        try {
            bytes = arquivo.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Não foi possível ler o arquivo enviado.");
        }
        // O tipo vem dos bytes do arquivo, não do cabeçalho enviado pelo cliente (que pode mentir).
        String mime = TipoImagem.detectar(bytes);
        if (mime == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Formato não suportado. Envie PNG, JPEG ou WEBP.");
        }
        if (!gemini.habilitado() || simularIndisponivel) {
            throw new IaIndisponivelException(
                    "A leitura de imagem depende da IA e ela não está disponível agora.", null);
        }

        ResultadoImagem leitura = gemini.analisarImagem(bytes, mime);
        if (!leitura.legivel()) {
            String motivo = leitura.motivo() == null || leitura.motivo().isBlank()
                    ? "A imagem não parece conter uma conversa legível." : leitura.motivo();
            throw new ImagemIlegivelException(motivo);
        }
        ResultadoAnalise a = leitura.analise();
        return new AnaliseImagemResponse(true, a.motor(), leitura.textoExtraido(), a.risco(), a.pontuacao(),
                a.sinais(), a.dica(), ProximoPasso.paraRisco(a.risco()), false,
                "Análise feita por IA a partir do print; pode errar. Ausência de sinais não prova que o pagamento é seguro. "
                        + "A imagem foi processada em memória e não foi armazenada.",
                a.fontes().stream().map(base::porId).filter(java.util.Objects::nonNull)
                        .map(AnaliseMensagemService::paraDto).toList());
    }

    /** A IA respondeu, mas a imagem não é uma conversa que dê para analisar. */
    public static class ImagemIlegivelException extends RuntimeException {
        public ImagemIlegivelException(String mensagem) {
            super(mensagem);
        }
    }
}
