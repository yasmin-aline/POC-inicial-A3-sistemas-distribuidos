package br.com.pixseguro.rag;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Base de conhecimento do Sentinela Pix (o "R" do RAG). Carrega os trechos de
 * {@code rag/conhecimento.json} e permite buscar por relevância ou por id.
 * Para ampliar a base basta acrescentar trechos ao JSON, sem mexer no código.
 */
@Component
public class BaseConhecimento {

    private static final Logger LOG = LoggerFactory.getLogger(BaseConhecimento.class);
    private static final String ARQUIVO = "rag/conhecimento.json";

    private final Map<String, Trecho> porId = new LinkedHashMap<>();
    private final Indice indice;

    public BaseConhecimento(ObjectMapper mapper) {
        List<Trecho> lidos;
        try (InputStream in = new ClassPathResource(ARQUIVO).getInputStream()) {
            lidos = mapper.readValue(in, new TypeReference<List<Trecho>>() {});
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível ler a base de conhecimento (" + ARQUIVO + ")", e);
        }
        for (Trecho t : lidos) {
            if (porId.putIfAbsent(t.id(), t) != null) {
                throw new IllegalStateException("Trecho repetido na base de conhecimento: " + t.id());
            }
        }
        this.indice = new Indice(List.copyOf(porId.values()));
        LOG.info("Base de conhecimento carregada: {} trechos", porId.size());
    }

    public Trecho porId(String id) {
        return id == null ? null : porId.get(id);
    }

    public List<Trecho> todos() {
        return List.copyOf(porId.values());
    }

    public List<Trecho> buscar(String consulta, int k, Set<String> categorias) {
        return indice.buscar(consulta, k, categorias).stream().map(Indice.Achado::trecho).toList();
    }

    public List<Trecho> porCategoria(String categoria) {
        return porId.values().stream().filter(t -> t.categoria().equals(categoria)).toList();
    }
}
