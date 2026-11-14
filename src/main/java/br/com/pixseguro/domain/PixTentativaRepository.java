package br.com.pixseguro.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PixTentativaRepository extends JpaRepository<PixTentativa, String> {

    List<PixTentativa> findAllByUsuarioIdOrderByCriadaEmDesc(Long usuarioId);

    Optional<PixTentativa> findByIdAndUsuarioId(String id, Long usuarioId);
}
