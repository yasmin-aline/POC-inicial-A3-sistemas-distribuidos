package br.com.pixseguro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "pixseguro.limite-imagem-por-minuto=2")
@AutoConfigureMockMvc
@Import(AuthTestConfig.class)
class LimiteImagemTest {

    @Autowired
    MockMvc mvc;

    @Test
    void terceiraAnaliseNoMesmoMinutoRecebe429ComRetryAfter() throws Exception {
        var arquivo = new MockMultipartFile("imagem", "x.png", "image/png", new byte[]{1, 2, 3});
        for (int i = 0; i < 2; i++) {
            int status = mvc.perform(multipart("/api/mensagens/analise-imagem").file(arquivo))
                    .andReturn().getResponse().getStatus();
            assertNotEquals(429, status); // 415 por não ser imagem de verdade: passou pelo limitador
        }
        var resposta = mvc.perform(multipart("/api/mensagens/analise-imagem").file(arquivo)).andReturn().getResponse();
        assertEquals(429, resposta.getStatus());
        assertEquals("60", resposta.getHeader("Retry-After"));
    }
}
