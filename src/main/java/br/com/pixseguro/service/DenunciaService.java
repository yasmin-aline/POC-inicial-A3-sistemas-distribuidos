package br.com.pixseguro.service;

import br.com.pixseguro.domain.Denuncia;
import br.com.pixseguro.domain.DenunciaRepository;
import br.com.pixseguro.domain.ProximoPasso;
import br.com.pixseguro.domain.Risco;
import br.com.pixseguro.web.Dtos.DenunciaDetalhe;
import br.com.pixseguro.web.Dtos.DenunciaRequest;
import br.com.pixseguro.web.Dtos.DenunciaResponse;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** "Denuncia a chave Pix no sistema" e o que acontece depois (MED, B.O. e alerta). */
@Service
public class DenunciaService {

    private final DenunciaRepository repo;
    private final ChaveHasher hasher;

    public DenunciaService(DenunciaRepository repo, ChaveHasher hasher) {
        this.repo = repo;
        this.hasher = hasher;
    }

    /** Cria o alerta e registra quem o criou. */
    @Transactional
    public DenunciaResponse denunciar(DenunciaRequest req, Long usuarioId) {
        String hash = hasher.hash(req.chave());
        String descricao = limpar(req.descricao());
        Denuncia criada = repo.save(new Denuncia(hash, descricao, req.jaFezPix(), usuarioId));

        long total = repo.countByChaveHash(hash);
        List<String> orientacoes = new ArrayList<>();
        ProximoPasso passo;

        if (req.jaFezPix()) {
            passo = ProximoPasso.PEDIR_DEVOLUCAO_MED_E_REGISTRAR_BO;
            orientacoes.add("Acione o seu banco ou app agora e peça a devolução pelo MED (Mecanismo Especial de Devolução).");
            orientacoes.add("Registre um boletim de ocorrência (B.O.), de preferência na delegacia online do seu estado.");
            orientacoes.add("Guarde comprovante, prints da conversa e os dados da chave.");
        } else {
            passo = ProximoPasso.ALERTA_PARA_PROXIMOS_USUARIOS;
        }
        orientacoes.add("Denúncia registrada. Os próximos usuários verão o alerta ao consultar essa chave.");

        return new DenunciaResponse(total, Risco.deDenuncias(total), true, passo, orientacoes, criada.getId());
    }

    @Transactional(readOnly = true)
    public List<DenunciaDetalhe> listar(Long usuarioId) {
        return repo.findAllByCriadaPorOrderByCriadaEmDesc(usuarioId).stream().map(DenunciaService::detalhe).toList();
    }

    @Transactional(readOnly = true)
    public DenunciaDetalhe buscar(Long id, Long usuarioId) {
        return detalhe(daPessoa(id, usuarioId));
    }

    @Transactional
    public DenunciaDetalhe atualizar(Long id, Long usuarioId, String descricao, boolean jaFezPix) {
        Denuncia denuncia = daPessoa(id, usuarioId);
        denuncia.atualizar(limpar(descricao), jaFezPix);
        return detalhe(denuncia);
    }

    @Transactional
    public void excluir(Long id, Long usuarioId) {
        repo.delete(daPessoa(id, usuarioId));
    }

    /** Alerta de outra pessoa responde igual a alerta inexistente (404), para nao revelar que ele existe. */
    private Denuncia daPessoa(Long id, Long usuarioId) {
        return repo.findByIdAndCriadaPor(id, usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alerta não encontrado."));
    }

    private static DenunciaDetalhe detalhe(Denuncia d) {
        return new DenunciaDetalhe(d.getId(), d.getDescricao(), d.isJaFezPix(), d.getCriadaEm());
    }

    private static String limpar(String descricao) {
        return descricao == null || descricao.isBlank() ? null : descricao.trim();
    }
}
