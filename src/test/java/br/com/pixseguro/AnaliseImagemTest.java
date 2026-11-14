package br.com.pixseguro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.pixseguro.domain.DenunciaRepository;
import br.com.pixseguro.domain.PixTentativaRepository;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testa o fluxo do print de ponta a ponta contra um servidor HTTP que imita o Gemini:
 * assim o parsing real de {@code AnalisadorGemini} é exercitado sem rede nem chave de API.
 */
@SpringBootTest(properties = "pixseguro.limite-imagem-por-minuto=0")
@AutoConfigureMockMvc
@Import(AuthTestConfig.class)
class AnaliseImagemTest {

    private static HttpServer gemini;
    private static final AtomicReference<String> respostaDoGemini = new AtomicReference<>();
    private static final AtomicReference<String> ultimoCorpoRecebido = new AtomicReference<>();

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @BeforeAll
    static void sobeGeminiFalso() throws IOException {
        gemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        gemini.createContext("/", ex -> {
            ultimoCorpoRecebido.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] corpo = respostaDoGemini.get().getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, corpo.length);
            ex.getResponseBody().write(corpo);
            ex.close();
        });
        gemini.start();
    }

    @AfterAll
    static void derrubaGeminiFalso() {
        gemini.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("pixseguro.ia.base-url", () -> "http://127.0.0.1:" + gemini.getAddress().getPort());
        r.add("pixseguro.ia.api-key", () -> "chave-de-teste");
    }

    @Autowired MockMvc mvc;
    @Autowired org.springframework.core.env.Environment env;
    @Autowired DenunciaRepository denuncias;
    @Autowired PixTentativaRepository tentativas;

    @BeforeEach
    void limpa() {
        ultimoCorpoRecebido.set(null);
    }

    /** Monta a resposta no formato do Gemini, deixando o Jackson cuidar do escape (quebras de linha, aspas). */
    private static String envelope(String jsonDaIa) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("candidates",
                    List.of(Map.of("content", Map.of("parts", List.of(Map.of("text", jsonDaIa)))))));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private MockMultipartFile png() {
        return new MockMultipartFile("imagem", "print.png", "image/png", PNG);
    }

    @Test
    void printDeFalsoParenteEhClassificadoComoAlto() throws Exception {
        respostaDoGemini.set(envelope("""
                {"legivel":true,"textoExtraido":"Oi mãe, mudei de número. Faz um Pix urgente?",
                 "risco":"ALTO","pontuacao":9,"sinais":["Diz ter trocado de número","Pressão de urgência"],
                 "dica":"Não pague. Ligue para a pessoa em um número que você já conhecia."}"""));
        long denunciasAntes = denuncias.count();
        long tentativasAntes = tentativas.count();

        mvc.perform(multipart("/api/mensagens/analise-imagem").file(png()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iaDisponivel").value(true))
                .andExpect(jsonPath("$.motor").value("GEMINI"))
                .andExpect(jsonPath("$.risco").value("ALTO"))
                .andExpect(jsonPath("$.textoExtraido").value("Oi mãe, mudei de número. Faz um Pix urgente?"))
                .andExpect(jsonPath("$.sinais.length()").value(2))
                .andExpect(jsonPath("$.proximoPasso").value("NAO_PAGAR_E_CONFIRMAR_POR_OUTRO_CANAL"))
                .andExpect(jsonPath("$.imagemArmazenada").value(false));

        // Nada foi gravado no banco por causa do print.
        assertEquals(denunciasAntes, denuncias.count());
        assertEquals(tentativasAntes, tentativas.count());
    }

    @Test
    void imagemVaiParaOGeminiEmBase64ComTipoDetectadoPelosBytes() throws Exception {
        respostaDoGemini.set(envelope("""
                {"legivel":true,"textoExtraido":"Oi, vamos almoçar?","risco":"BAIXO","pontuacao":0,
                 "sinais":[],"dica":"Sem sinais comuns de golpe."}"""));
        // O cliente diz que é JPEG, mas os bytes são PNG: vale o que os bytes dizem.
        var mentiroso = new MockMultipartFile("imagem", "x.jpg", "image/jpeg", PNG);

        mvc.perform(multipart("/api/mensagens/analise-imagem").file(mentiroso))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.risco").value("BAIXO"))
                .andExpect(jsonPath("$.proximoPasso").value("SEGUIR_COM_PAGAMENTO_CONFERINDO_NOME"));

        String enviado = ultimoCorpoRecebido.get();
        assertTrue(enviado.contains("\"mimeType\":\"image/png\""), enviado);
        assertTrue(enviado.contains(Base64.getEncoder().encodeToString(PNG)));
    }

    @Test
    void imagemSemConversaLegivelRetorna422() throws Exception {
        respostaDoGemini.set(envelope("""
                {"legivel":false,"textoExtraido":"","risco":"BAIXO","pontuacao":0,"sinais":[],
                 "dica":"A imagem é uma foto de paisagem, sem conversa."}"""));
        mvc.perform(multipart("/api/mensagens/analise-imagem").file(png()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("A imagem é uma foto de paisagem, sem conversa."));
    }

    @Test
    void respostaMalformadaDaIaVira503() throws Exception {
        respostaDoGemini.set(envelope("isso não é json"));
        mvc.perform(multipart("/api/mensagens/analise-imagem").file(png()))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void arquivoQueNaoEhImagemRetorna415SemChamarAIa() throws Exception {
        var texto = new MockMultipartFile("imagem", "x.png", "image/png", "não sou imagem".getBytes());
        mvc.perform(multipart("/api/mensagens/analise-imagem").file(texto))
                .andExpect(status().isUnsupportedMediaType());
        assertEquals(null, ultimoCorpoRecebido.get());
    }

    @Test
    void arquivoVazioRetorna400() throws Exception {
        var vazio = new MockMultipartFile("imagem", "x.png", "image/png", new byte[0]);
        mvc.perform(multipart("/api/mensagens/analise-imagem").file(vazio))
                .andExpect(status().isBadRequest());
    }

    @Test
    void imagemMaiorQue5MbRetorna413() throws Exception {
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, grande, 0, PNG.length);
        mvc.perform(multipart("/api/mensagens/analise-imagem")
                        .file(new MockMultipartFile("imagem", "grande.png", "image/png", grande)))
                .andExpect(status().isPayloadTooLarge());
        assertEquals(null, ultimoCorpoRecebido.get());
    }

    @Test
    void semParteImagemRetorna400() throws Exception {
        mvc.perform(multipart("/api/mensagens/analise-imagem"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadFicaEmMemoriaEmVezDeArquivoTemporario() {
        // Com threshold igual ao limite, o Tomcat nunca grava o print em arquivo temporário.
        assertEquals("5MB", env.getProperty("spring.servlet.multipart.file-size-threshold"));
        assertEquals("5MB", env.getProperty("spring.servlet.multipart.max-file-size"));
    }
}
