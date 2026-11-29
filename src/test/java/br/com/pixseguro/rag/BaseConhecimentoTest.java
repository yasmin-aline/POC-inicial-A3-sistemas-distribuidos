package br.com.pixseguro.rag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BaseConhecimentoTest {

    private final BaseConhecimento base = new BaseConhecimento(new ObjectMapper());

    @Test
    void todosOsTrechosTemIdTituloTextoEFonte() {
        Set<String> categorias = Set.of("med", "prova", "protecao", "golpe", "juridico");
        Set<String> ids = new HashSet<>();
        for (Trecho t : base.todos()) {
            assertFalse(t.id().isBlank());
            assertTrue(ids.add(t.id()), "id repetido: " + t.id());
            assertFalse(t.titulo().isBlank(), t.id());
            assertFalse(t.texto().isBlank(), t.id());
            assertFalse(t.fonte().isBlank(), t.id());
            assertTrue(categorias.contains(t.categoria()), t.id() + " tem categoria inválida");
        }
    }

    @Test
    void trechoOficialSempreTemLinkParaConferir() {
        for (Trecho t : base.todos()) {
            if (t.oficial()) {
                assertTrue(t.url() != null && t.url().startsWith("https://"), t.id() + " é oficial e não tem link");
            }
        }
    }

    @Test
    void trechosBasicosDoDossieExistem() {
        for (String id : List.of("med-autoatendimento", "med-prazo-80-dias", "med-prazos", "med-sem-saldo",
                "prova-prints", "prova-bo")) {
            assertNotNull(base.porId(id), id);
        }
    }

    @Test
    void mensagemDeFalsoParenteRecuperaATipologiaCerta() {
        List<Trecho> r = base.buscar("Oi mãe, mudei de número. Meu celular quebrou. Faz um Pix urgente, não liga agora.",
                3, Set.of("golpe"));
        assertEquals("golpe-falso-parente", r.get(0).id());
    }

    @Test
    void perguntaSobreDemoraRecuperaOsPrazosDeDevolucao() {
        List<Trecho> r = base.buscar("quanto tempo demora para devolver o dinheiro do pix", 2, null);
        assertEquals("med-prazos", r.get(0).id());
    }

    @Test
    void perguntaSobrePrazoParaContestarRecuperaOsOitentaDias() {
        List<Trecho> r = base.buscar("perdi o prazo? já faz 100 dias", 2, Set.of("med"));
        assertEquals("med-prazo-80-dias", r.get(0).id());
    }

    @Test
    void buscaSemTermoConhecidoNaoDevolveNada() {
        assertTrue(base.buscar("xyzzy plugh", 3, null).isEmpty());
    }

    @Test
    void buscaEhDeterministica() {
        String q = "boleto com valor diferente e chave pix de outra pessoa";
        assertEquals(base.buscar(q, 5, null), base.buscar(q, 5, null));
    }

    @Test
    void trechoJuridicoDizQueOAppNaoClassificaCrime() {
        // Garante a correção do erro de "falsidade ideológica": a base manda descrever fatos, não enquadrar.
        String texto = base.porId("juridico-enquadramento").texto();
        assertTrue(texto.contains("não classifica o crime"));
    }
}
