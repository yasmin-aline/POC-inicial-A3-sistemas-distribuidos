package br.com.pixseguro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.pixseguro.domain.Denuncia;
import br.com.pixseguro.domain.DenunciaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** CRUD de alertas (denuncias): criar, consultar, atualizar, excluir, posse dos dados e erros. */
@SpringBootTest(properties = "pixseguro.limite-auth-por-minuto=0")
@AutoConfigureMockMvc
class DenunciaCrudTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired DenunciaRepository denuncias;

    private String json(Map<String, ?> campos) throws Exception {
        return mapper.writeValueAsString(campos);
    }

    private String chaveNova() {
        return "golpe-" + UUID.randomUUID() + "@demo.invalid";
    }

    /** Cria um alerta pela API e devolve o id. */
    private long criar(ContaDeTeste conta, String chave, String descricao) throws Exception {
        String corpo = mvc.perform(post("/api/denuncias").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("chave", chave, "descricao", descricao, "jaFezPix", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.denunciaId").isNumber())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(corpo).get("denunciaId").asLong();
    }

    @Test
    void criarGravaOAlertaNoBancoVinculadoAQuemDenunciou() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        long id = criar(conta, chaveNova(), "Pediu Pix dizendo ser meu filho");

        Denuncia gravada = denuncias.findById(id).orElseThrow();
        assertEquals(conta.id, gravada.getCriadaPor());
        assertEquals("Pediu Pix dizendo ser meu filho", gravada.getDescricao());
    }

    @Test
    void consultaEListagemMostramSoOsAlertasDaPropriaConta() throws Exception {
        ContaDeTeste ana = ContaDeTeste.nova(mvc, mapper);
        ContaDeTeste beto = ContaDeTeste.nova(mvc, mapper);
        long idAna = criar(ana, chaveNova(), "alerta da Ana");
        criar(beto, chaveNova(), "alerta do Beto");

        mvc.perform(get("/api/denuncias/" + idAna).header("Authorization", ana.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idAna))
                .andExpect(jsonPath("$.descricao").value("alerta da Ana"));

        mvc.perform(get("/api/denuncias").header("Authorization", ana.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].descricao").value("alerta da Ana"));
    }

    @Test
    void atualizarMudaADescricaoENoBanco() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        long id = criar(conta, chaveNova(), "texto antigo");

        mvc.perform(put("/api/denuncias/" + id).header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("descricao", "texto corrigido", "jaFezPix", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("texto corrigido"))
                .andExpect(jsonPath("$.jaFezPix").value(true));

        Denuncia gravada = denuncias.findById(id).orElseThrow();
        assertEquals("texto corrigido", gravada.getDescricao());
        assertTrue(gravada.isJaFezPix());
    }

    @Test
    void excluirRemoveDoBancoEDepoisDa404() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        long id = criar(conta, chaveNova(), "para apagar");

        mvc.perform(delete("/api/denuncias/" + id).header("Authorization", conta.bearer()))
                .andExpect(status().isNoContent());

        assertTrue(denuncias.findById(id).isEmpty());
        mvc.perform(get("/api/denuncias/" + id).header("Authorization", conta.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/denuncias/" + id).header("Authorization", conta.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void alertaDeOutraContaResponde404ENaoMuda() throws Exception {
        ContaDeTeste dona = ContaDeTeste.nova(mvc, mapper);
        ContaDeTeste intrusa = ContaDeTeste.nova(mvc, mapper);
        long id = criar(dona, chaveNova(), "so da dona");

        mvc.perform(get("/api/denuncias/" + id).header("Authorization", intrusa.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/denuncias/" + id).header("Authorization", intrusa.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("descricao", "invadido", "jaFezPix", false))))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/denuncias/" + id).header("Authorization", intrusa.bearer()))
                .andExpect(status().isNotFound());

        assertEquals("so da dona", denuncias.findById(id).orElseThrow().getDescricao());
    }

    @Test
    void idInexistenteDa404() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        mvc.perform(get("/api/denuncias/999999999").header("Authorization", conta.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/denuncias/999999999").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("descricao", "x", "jaFezPix", false))))
                .andExpect(status().isNotFound());
    }

    @Test
    void dadosInvalidosDevolvem400() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        long id = criar(conta, chaveNova(), "ok");

        mvc.perform(post("/api/denuncias").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("chave", "", "descricao", "sem chave", "jaFezPix", false))))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/denuncias/" + id).header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("descricao", "x".repeat(501), "jaFezPix", false))))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/denuncias/abc").header("Authorization", conta.bearer()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void semTokenTodasAsOperacoesDevolvem401() throws Exception {
        mvc.perform(get("/api/denuncias")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/denuncias/1")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/denuncias/1").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("descricao", "x", "jaFezPix", false)))).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/denuncias/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void apagarAContaMantemOAlertaDaComunidadeSemDono() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        long id = criar(conta, chaveNova(), "fica para a comunidade");

        mvc.perform(delete("/api/usuarios/eu").header("Authorization", conta.bearer()))
                .andExpect(status().isNoContent());

        Denuncia restante = denuncias.findById(id).orElseThrow(); // FK ON DELETE SET NULL
        assertNull(restante.getCriadaPor());
    }
}
