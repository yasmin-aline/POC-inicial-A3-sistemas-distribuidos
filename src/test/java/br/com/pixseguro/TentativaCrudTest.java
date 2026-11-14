package br.com.pixseguro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.pixseguro.domain.PixTentativaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** CRUD de transacoes (tentativas de Pix do sandbox): criar, consultar, atualizar, excluir, posse e erros. */
@SpringBootTest(properties = {"pixseguro.limite-auth-por-minuto=0", "pixseguro.ia.simular-indisponivel=true"})
@AutoConfigureMockMvc
class TentativaCrudTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PixTentativaRepository tentativas;

    private static final String TENTATIVA = """
            {"valor":120.50,"chave":"loja@demo.invalid","nomeEsperado":"Loja Boa",
             "nomeRecebedor":"Loja Boa","novoDestinatario":false,
             "dispositivoConfiavel":true,"valorForaDoPerfil":false}
            """;

    private String json(Map<String, ?> campos) throws Exception {
        return mapper.writeValueAsString(campos);
    }

    private String criar(ContaDeTeste conta) throws Exception {
        String corpo = mvc.perform(post("/api/sandbox/pix/preflight").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(TENTATIVA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transferenciaExecutada").value(false))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(corpo).get("tentativaId").asText();
    }

    @Test
    void criarGravaATentativaVinculadaAConta() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        String id = criar(conta);

        var gravada = tentativas.findById(id).orElseThrow();
        assertEquals(conta.id, gravada.getUsuarioId());
    }

    @Test
    void consultarEListarMostramSoAsTentativasDaPropriaConta() throws Exception {
        ContaDeTeste ana = ContaDeTeste.nova(mvc, mapper);
        ContaDeTeste beto = ContaDeTeste.nova(mvc, mapper);
        String idAna = criar(ana);
        criar(beto);
        criar(beto);

        mvc.perform(get("/api/sandbox/pix/tentativas/" + idAna).header("Authorization", ana.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tentativaId").value(idAna));

        mvc.perform(get("/api/sandbox/pix/tentativas").header("Authorization", ana.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/sandbox/pix/tentativas").header("Authorization", beto.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void atualizarGuardaAObservacaoNoBanco() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        String id = criar(conta);

        mvc.perform(patch("/api/sandbox/pix/tentativas/" + id).header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("observacao", "Liguei para a loja e confirmei"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.observacao").value("Liguei para a loja e confirmei"));

        assertEquals("Liguei para a loja e confirmei", tentativas.findById(id).orElseThrow().getObservacao());
        mvc.perform(get("/api/sandbox/pix/tentativas/" + id).header("Authorization", conta.bearer()))
                .andExpect(jsonPath("$.observacao").value("Liguei para a loja e confirmei"));
    }

    @Test
    void excluirRemoveDoBancoEDepoisDa404() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        String id = criar(conta);

        mvc.perform(delete("/api/sandbox/pix/tentativas/" + id).header("Authorization", conta.bearer()))
                .andExpect(status().isNoContent());

        assertTrue(tentativas.findById(id).isEmpty());
        mvc.perform(get("/api/sandbox/pix/tentativas/" + id).header("Authorization", conta.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void tentativaDeOutraContaResponde404ENaoMuda() throws Exception {
        ContaDeTeste dona = ContaDeTeste.nova(mvc, mapper);
        ContaDeTeste intrusa = ContaDeTeste.nova(mvc, mapper);
        String id = criar(dona);

        mvc.perform(get("/api/sandbox/pix/tentativas/" + id).header("Authorization", intrusa.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/sandbox/pix/tentativas/" + id).header("Authorization", intrusa.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("observacao", "invadido"))))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/sandbox/pix/tentativas/" + id).header("Authorization", intrusa.bearer()))
                .andExpect(status().isNotFound());

        assertTrue(tentativas.findById(id).isPresent());
    }

    @Test
    void erros400e404() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        String id = criar(conta);

        mvc.perform(get("/api/sandbox/pix/tentativas/nao-existe").header("Authorization", conta.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/sandbox/pix/tentativas/" + id).header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("observacao", "x".repeat(301)))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/sandbox/pix/preflight").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valor\":-5,\"chave\":\"a@b.c\",\"nomeEsperado\":\"A\",\"nomeRecebedor\":\"A\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void semTokenTodasAsOperacoesDevolvem401() throws Exception {
        mvc.perform(get("/api/sandbox/pix/tentativas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sandbox/pix/tentativas/x")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/sandbox/pix/tentativas/x").contentType(MediaType.APPLICATION_JSON)
                .content("{\"observacao\":\"a\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/sandbox/pix/tentativas/x")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/sandbox/pix/preflight").contentType(MediaType.APPLICATION_JSON).content(TENTATIVA))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apagarAContaApagaAsTentativasEmCascata() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        String id = criar(conta);

        mvc.perform(delete("/api/usuarios/eu").header("Authorization", conta.bearer()))
                .andExpect(status().isNoContent());

        assertTrue(tentativas.findById(id).isEmpty()); // FK ON DELETE CASCADE
    }
}
