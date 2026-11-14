package br.com.pixseguro;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Freia tentativas de adivinhar senha: depois do limite, o login responde 429. */
@SpringBootTest(properties = "pixseguro.limite-auth-por-minuto=3")
@AutoConfigureMockMvc
class LimiteAutenticacaoTest {

    @Autowired MockMvc mvc;

    @Test
    void quartaTentativaDeLoginNoMinutoDevolve429() throws Exception {
        String corpo = "{\"email\":\"ninguem@exemplo.com\",\"senha\":\"senha-errada-123\"}";
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
    }
}
