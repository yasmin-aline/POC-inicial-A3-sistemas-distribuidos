package br.com.pixseguro;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.com.pixseguro.domain.Usuario;
import br.com.pixseguro.security.JwtService;
import br.com.pixseguro.service.UsuarioService;
import java.util.UUID;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Faz todo MockMvc do teste mandar um JWT valido de uma usuaria de teste, para os testes antigos
 * (que nao tratam de login) continuarem passando com a API protegida. Use com @Import.
 */
@TestConfiguration
public class AuthTestConfig {

    @Bean
    MockMvcBuilderCustomizer tokenPadrao(UsuarioService usuarios, JwtService jwt) {
        Usuario usuaria = usuarios.registrar("Usuaria de Teste",
                "teste-" + UUID.randomUUID() + "@exemplo.com", "senha-de-teste-123");
        String token = jwt.emitir(usuaria).accessToken();
        return builder -> builder.defaultRequest(get("/").header("Authorization", "Bearer " + token));
    }
}
