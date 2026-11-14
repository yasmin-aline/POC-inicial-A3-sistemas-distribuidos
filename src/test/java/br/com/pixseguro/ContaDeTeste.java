package br.com.pixseguro;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Cria uma conta de verdade pela API (cadastro + login) e guarda o id e o token dela. */
final class ContaDeTeste {

    static final String SENHA = "senha-segura-123";

    final Long id;
    final String email;
    final String token;

    private ContaDeTeste(Long id, String email, String token) {
        this.id = id;
        this.email = email;
        this.token = token;
    }

    static ContaDeTeste nova(MockMvc mvc, ObjectMapper mapper) throws Exception {
        String email = "conta-" + UUID.randomUUID() + "@exemplo.com";
        MvcResult cadastro = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("nome", "Conta de Teste", "email", email, "senha", SENHA))))
                .andExpect(status().isCreated()).andReturn();
        Long id = mapper.readTree(cadastro.getResponse().getContentAsString()).get("id").asLong();
        return new ContaDeTeste(id, email, login(mvc, mapper, email, SENHA));
    }

    static String login(MockMvc mvc, ObjectMapper mapper, String email, String senha) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "senha", senha))))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }

    String bearer() {
        return "Bearer " + token;
    }
}
