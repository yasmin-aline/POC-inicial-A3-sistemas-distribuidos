package br.com.pixseguro;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Dossiê e fontes da base de conhecimento, de ponta a ponta, contra um servidor que imita o Gemini.
 * O servidor falso olha o prompt recebido: pedido com "REFERÊNCIAS:" é a etapa de orientação do dossiê.
 */
@SpringBootTest(properties = "pixseguro.limite-imagem-por-minuto=0")
@AutoConfigureMockMvc
@Import(AuthTestConfig.class)
class DossieApiTest {

    private static HttpServer gemini;
    private static final AtomicReference<Function<String, String>> resposta = new AtomicReference<>();
    private static final List<String> corposRecebidos = Collections.synchronizedList(new ArrayList<>());

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    private static final String EXTRACAO = """
            {"legivel":true,
             "textoExtraido":"Oi mãe, mudei de número. Meu celular quebrou. Faz um Pix de R$ 980,00 urgente. Não liga agora.",
             "tipoGolpe":"falso_parente",
             "resumo":"Alguém se passou pela filha, disse ter trocado de número e pediu um Pix urgente.",
             "linhaDoTempo":[{"quando":"10:20","evento":"Diz ter trocado de número"}],
             "valores":[{"valor":"R$ 980,00","contexto":"pedido urgente"}],
             "chavesPix":[{"chave":"inventada@exemplo.com","tipo":"EMAIL","contexto":""}],
             "contatos":[],
             "indicios":[{"descricao":"Diz ter trocado de número","trecho":"mudei de número"}]}""";

    private static final String ORIENTACAO = """
            {"orientacoes":[
              {"titulo":"Conteste no app do banco","texto":"Abra a área Pix e use a contestação.","fontes":["med-autoatendimento"]},
              {"titulo":"Registre o B.O.","texto":"Faça o B.O. e anexe os prints.","fontes":["prova-bo"]},
              {"titulo":"Guarde as provas","texto":"Não apague a conversa.","fontes":["prova-prints"]},
              {"titulo":"Passo sem fonte","texto":"Deve ser descartado.","fontes":[]}]}""";

    @BeforeAll
    static void sobeGeminiFalso() throws IOException {
        gemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        gemini.createContext("/", ex -> {
            String corpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            corposRecebidos.add(corpo);
            byte[] saida = envelope(resposta.get().apply(corpo)).getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, saida.length);
            ex.getResponseBody().write(saida);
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

    @BeforeEach
    void limpa() {
        corposRecebidos.clear();
        resposta.set(corpo -> corpo.contains("REFERÊNCIAS:") ? ORIENTACAO : EXTRACAO);
    }

    private static String envelope(String jsonDaIa) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("candidates",
                    List.of(Map.of("content", Map.of("parts", List.of(Map.of("text", jsonDaIa)))))));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static MockMultipartFile png() {
        return new MockMultipartFile("imagens", "print.png", "image/png", PNG);
    }

    @Test
    void dossieCompletoTemLinhaDoTempoPrazoOrientacoesComFonteETextoParaOBanco() throws Exception {
        String dataDoPix = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusDays(31).toString();
        mvc.perform(multipart("/api/dossie").file(png()).param("dataDoPix", dataDoPix).param("valor", "980,00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoGolpe").value("falso_parente"))
                .andExpect(jsonPath("$.tipoGolpeRotulo").value("Golpe do falso parente ou amigo"))
                .andExpect(jsonPath("$.linhaDoTempo.length()").value(1))
                .andExpect(jsonPath("$.valores[0].verificado").value(true))
                .andExpect(jsonPath("$.chavesPix[0].verificado").value(false))
                .andExpect(jsonPath("$.indicios[0].verificado").value(true))
                .andExpect(jsonPath("$.prazo.status").value("dentro_do_prazo"))
                .andExpect(jsonPath("$.prazo.diasRestantes").value(49))
                .andExpect(jsonPath("$.orientacoesPorIa").value(true))
                .andExpect(jsonPath("$.orientacoes.length()").value(3))
                .andExpect(jsonPath("$.orientacoes[0].fontes[0]").value("med-autoatendimento"))
                .andExpect(jsonPath("$.fontes.length()").value(3))
                .andExpect(jsonPath("$.fontes[0].url").value(containsString("bcb.gov.br")))
                .andExpect(jsonPath("$.textoContestacao").value(containsString("Mecanismo Especial de Devolução")))
                // dado não conferido na transcrição não vai para o texto que segue ao banco
                .andExpect(jsonPath("$.textoContestacao").value(not(containsString("inventada@exemplo.com"))))
                .andExpect(jsonPath("$.imagemArmazenada").value(false));
    }

    @Test
    void referenciasDaBaseVaoNoPromptEAsImagensSoNaPrimeiraEtapa() throws Exception {
        mvc.perform(multipart("/api/dossie").file(png())).andExpect(status().isOk());
        assertEquals(2, corposRecebidos.size());
        assertTrue(corposRecebidos.get(0).contains("inlineData"));
        assertTrue(corposRecebidos.get(1).contains("REFERÊNCIAS:"));
        assertTrue(corposRecebidos.get(1).contains("[med-prazos]"));
        assertTrue(!corposRecebidos.get(1).contains("inlineData"), "a etapa de orientação não recebe a imagem");
    }

    @Test
    void semCitarFonteValidaEntramOsTrechosOficiais() throws Exception {
        resposta.set(corpo -> corpo.contains("REFERÊNCIAS:")
                ? "{\"orientacoes\":[{\"titulo\":\"x\",\"texto\":\"y\",\"fontes\":[\"id-inventado\"]}]}" : EXTRACAO);
        mvc.perform(multipart("/api/dossie").file(png()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orientacoesPorIa").value(false))
                .andExpect(jsonPath("$.orientacoes.length()").value(6))
                .andExpect(jsonPath("$.prazo.status").value("sem_data"));
    }

    @Test
    void semImagensRetorna400() throws Exception {
        mvc.perform(multipart("/api/dossie")).andExpect(status().isBadRequest());
        assertTrue(corposRecebidos.isEmpty());
    }

    @Test
    void maisDeTresImagensRetorna400() throws Exception {
        mvc.perform(multipart("/api/dossie").file(png()).file(png()).file(png()).file(png()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void arquivoQueNaoEhImagemRetorna415SemChamarAIa() throws Exception {
        var pdf = new MockMultipartFile("imagens", "x.png", "image/png", "%PDF-1.4".getBytes());
        mvc.perform(multipart("/api/dossie").file(pdf)).andExpect(status().isUnsupportedMediaType());
        assertTrue(corposRecebidos.isEmpty());
    }

    @Test
    void dataInvalidaRetorna400() throws Exception {
        mvc.perform(multipart("/api/dossie").file(png()).param("dataDoPix", "29/10/2026"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void imagemSemConversaRetorna422() throws Exception {
        resposta.set(corpo -> "{\"legivel\":false,\"resumo\":\"Foto de paisagem, sem conversa.\"}");
        mvc.perform(multipart("/api/dossie").file(png()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Foto de paisagem, sem conversa."));
    }

    @Test
    void respostaMalformadaDaIaVira503() throws Exception {
        resposta.set(corpo -> "isso não é json");
        mvc.perform(multipart("/api/dossie").file(png())).andExpect(status().isServiceUnavailable());
    }

    @Test
    void analiseDeTextoCitaFontesDaBaseEOPromptNaoPermiteEnquadramentoJuridico() throws Exception {
        resposta.set(corpo -> """
                {"risco":"ALTO","pontuacao":9,"sinais":["Diz ter trocado de número"],
                 "dica":"Ligue para a pessoa em um número que você já conhecia.",
                 "fontes":["golpe-falso-parente","id-inventado"]}""");
        mvc.perform(post("/api/mensagens/analise").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\":\"Oi mãe, mudei de número, faz um Pix urgente\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.risco").value("ALTO"))
                .andExpect(jsonPath("$.fontes.length()").value(1))
                .andExpect(jsonPath("$.fontes[0].id").value("golpe-falso-parente"));
        String enviado = corposRecebidos.get(0);
        assertTrue(enviado.contains("REFERÊNCIAS"));
        assertTrue(enviado.contains("Não classifique juridicamente"));
    }
}
