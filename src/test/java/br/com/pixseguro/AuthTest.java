package br.com.pixseguro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/** Cadastro, login e protecao dos endpoints por JWT. */
@SpringBootTest(properties = "pixseguro.limite-auth-por-minuto=0")
@AutoConfigureMockMvc
class AuthTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JwtEncoder encoder;

    private String json(Map<String, ?> campos) throws Exception {
        return mapper.writeValueAsString(campos);
    }

    private String emailNovo() {
        return "ana-" + UUID.randomUUID() + "@exemplo.com";
    }

    private void cadastrar(String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Ana", "email", email, "senha", "senha-segura-123"))))
                .andExpect(status().isCreated());
    }

    private String tokenAssinadoPor(JwtEncoder codificador, Instant emitidoEm, Instant expiraEm) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("pix-seguro").subject("1")
                .issuedAt(emitidoEm).expiresAt(expiraEm).build();
        return codificador.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void cadastroDevolve201SemExporSenhaNemHash() throws Exception {
        String email = emailNovo();
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Ana Souza", "email", email, "senha", "senha-segura-123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void emailRepetidoDevolve409MesmoComLetrasMaiusculas() throws Exception {
        String email = emailNovo();
        cadastrar(email);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Outra", "email", email.toUpperCase(), "senha", "senha-segura-123"))))
                .andExpect(status().isConflict());
    }

    @Test
    void dadosInvalidosNoCadastroDevolvem400() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Ana", "email", "isto-nao-e-email", "senha", "senha-segura-123"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nome", "Ana", "email", emailNovo(), "senha", "curta"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginCorretoDevolveUmTokenJwt() throws Exception {
        String email = emailNovo();
        cadastrar(email);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "senha", "senha-segura-123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").isNumber())
                .andExpect(jsonPath("$.accessToken").value(org.hamcrest.Matchers.matchesPattern("^[\\w-]+\\.[\\w-]+\\.[\\w-]+$")));
    }

    @Test
    void senhaErradaEEmailInexistenteDevolvemAMesma401() throws Exception {
        String email = emailNovo();
        cadastrar(email);
        MvcResult senhaErrada = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "senha", "senha-errada-999"))))
                .andExpect(status().isUnauthorized()).andReturn();
        MvcResult emailInexistente = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", emailNovo(), "senha", "senha-segura-123"))))
                .andExpect(status().isUnauthorized()).andReturn();
        String detalheA = mapper.readTree(senhaErrada.getResponse().getContentAsString()).get("detail").asText();
        String detalheB = mapper.readTree(emailInexistente.getResponse().getContentAsString()).get("detail").asText();
        assertEquals(detalheA, detalheB); // nao revela se o e-mail existe
    }

    @Test
    void rotaProtegidaSemTokenDevolve401() throws Exception {
        mvc.perform(get("/api/autodiagnostico/perguntas")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenInvalidoDevolve401() throws Exception {
        mvc.perform(get("/api/autodiagnostico/perguntas").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenValidoAbreARotaProtegida() throws Exception {
        ContaDeTeste conta = ContaDeTeste.nova(mvc, mapper);
        mvc.perform(get("/api/autodiagnostico/perguntas").header("Authorization", conta.bearer()))
                .andExpect(status().isOk());
    }

    @Test
    void tokenExpiradoDevolve401() throws Exception {
        String expirado = tokenAssinadoPor(encoder, Instant.now().minusSeconds(7200), Instant.now().minusSeconds(3600));
        mvc.perform(get("/api/autodiagnostico/perguntas").header("Authorization", "Bearer " + expirado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenAssinadoComOutraChaveDevolve401() throws Exception {
        byte[] outraChave = "uma-chave-completamente-diferente-da-do-app-123".getBytes();
        JwtEncoder falsificador = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(outraChave, "HmacSHA256")));
        String falso = tokenAssinadoPor(falsificador, Instant.now(), Instant.now().plusSeconds(3600));
        mvc.perform(get("/api/autodiagnostico/perguntas").header("Authorization", "Bearer " + falso))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void paginaDocumentacaoEVerificacaoDeSaudeSaoPublicas() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
