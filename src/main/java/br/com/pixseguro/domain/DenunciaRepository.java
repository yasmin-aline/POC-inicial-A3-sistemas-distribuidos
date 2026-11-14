package br.com.pixseguro.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DenunciaRepository extends JpaRepository<Denuncia, Long> {

    long countByChaveHash(String chaveHash);

    boolean existsByChaveHashAndDescricao(String chaveHash, String descricao);

    Optional<Denuncia> findFirstByChaveHashOrderByCriadaEmDesc(String chaveHash);

    List<Denuncia> findAllByCriadaPorOrderByCriadaEmDesc(Long usuarioId);

    Optional<Denuncia> findByIdAndCriadaPor(Long id, Long usuarioId);
}
