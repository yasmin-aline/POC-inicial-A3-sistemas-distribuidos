package br.com.pixseguro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.pixseguro.domain.Usuario;
import br.com.pixseguro.domain.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** CRUD da propria conta (usuarios) e persistencia no banco. */
@SpringBootTest(properties = "pixseguro.limite-auth-por-minuto=0")
@AutoConfigureMockMvc
class UsuarioCrudTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UsuarioRepository usuarios;

    private String json(Map<String, ?> campos) throws Exception {
        return mapper.writeValueAsString(campos);
    }

    @Test
    void consultaMostraOsDadosDaPropriaConta() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        mvc.perform(get("/api/usuarios/eu").header("Authorization", conta.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(conta.id))
                .andExpect(jsonPath("$.email").value(conta.email))
                .andExpect(jsonPath("$.nome").value("Conta de Teste"));
    }

    @Test
    void atualizaONomeEGravaNoBanco() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        mvc.perform(put("/api/usuarios/eu").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("nome", "Nome Novo"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Nome Novo"));
        assertEquals("Nome Novo", usuarios.findById(conta.id).orElseThrow().getNome());
    }

    @Test
    void trocaDeSenhaExigeASenhaAtualCorreta() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        String novaSenha = "outra-senha-456";

        mvc.perform(put("/api/usuarios/eu").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Conta de Teste", "novaSenha", novaSenha))))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/usuarios/eu").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Conta de Teste", "senhaAtual", "errada-errada-1", "novaSenha", novaSenha))))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/usuarios/eu").header("Authorization", conta.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Conta de Teste", "senhaAtual", ContaDeTeste.SENHA, "novaSenha", novaSenha))))
                .andExpect(status().isOk());

        // a senha nova passa a valer e a antiga deixa de valer
        ContaDeTeste.login(mvc, mapper, conta.email, novaSenha);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", conta.email, "senha", ContaDeTeste.SENHA))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void excluirApagaAContaDoBanco() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        mvc.perform(delete("/api/usuarios/eu").header("Authorization", conta.bearer()))
                .andExpect(status().isNoContent());

        assertTrue(usuarios.findById(conta.id).isEmpty());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", conta.email, "senha", ContaDeTeste.SENHA))))
                .andExpect(status().isUnauthorized());
        // o token antigo ainda e valido ate expirar, mas a conta nao existe mais
        mvc.perform(get("/api/usuarios/eu").header("Authorization", conta.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void semTokenNaoAcessaAConta() throws Exception {
        mvc.perform(get("/api/usuarios/eu")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/usuarios/eu")).andExpect(status().isUnauthorized());
    }

    @Test
    void obancoGuardaSoOHashDaSenha() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        Usuario gravado = usuarios.findByEmail(conta.email).orElseThrow();
        assertNotEquals(ContaDeTeste.SENHA, gravado.getSenhaHash());
        assertTrue(gravado.getSenhaHash().startsWith("$2")); // formato BCrypt
        assertTrue(gravado.getCriadoEm() != null);
    }
}
