package br.com.pixseguro.web;

import br.com.pixseguro.security.UsuarioAtual;
import br.com.pixseguro.service.DenunciaService;
import br.com.pixseguro.web.Dtos.AtualizaDenunciaRequest;
import br.com.pixseguro.web.Dtos.DenunciaDetalhe;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Leitura, edicao e exclusao dos alertas (denuncias) que a propria pessoa criou.
 * A criacao continua em POST /api/denuncias. Alerta de outra pessoa responde 404.
 */
@RestController
@RequestMapping("/api/denuncias")
@SecurityRequirement(name = "bearerAuth")
public class DenunciaController {

    private final DenunciaService denuncias;

    public DenunciaController(DenunciaService denuncias) {
        this.denuncias = denuncias;
    }

    @Operation(summary = "Lista os alertas que eu criei, do mais recente ao mais antigo")
    @GetMapping
    public List<DenunciaDetalhe> listar(@AuthenticationPrincipal Jwt jwt) {
        return denuncias.listar(UsuarioAtual.id(jwt));
    }

    @Operation(summary = "Consulta um alerta meu")
    @GetMapping("/{id}")
    public DenunciaDetalhe consultar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return denuncias.buscar(id, UsuarioAtual.id(jwt));
    }

    @Operation(summary = "Altera a descrição e o campo jaFezPix de um alerta meu")
    @PutMapping("/{id}")
    public DenunciaDetalhe atualizar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                     @Valid @RequestBody AtualizaDenunciaRequest req) {
        return denuncias.atualizar(id, UsuarioAtual.id(jwt), req.descricao(), req.jaFezPix());
    }

    @Operation(summary = "Exclui um alerta meu")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        denuncias.excluir(id, UsuarioAtual.id(jwt));
    }
}
