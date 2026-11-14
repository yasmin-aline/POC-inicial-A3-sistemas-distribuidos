package br.com.pixseguro.web;

import br.com.pixseguro.security.UsuarioAtual;
import br.com.pixseguro.service.PixPreflightService;
import br.com.pixseguro.web.Dtos.ObservacaoRequest;
import br.com.pixseguro.web.Dtos.PreflightPixResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Transacoes Pix simuladas da propria pessoa (nenhuma e um pagamento real).
 * A criacao e POST /api/sandbox/pix/preflight. Simulacao de outra pessoa responde 404.
 */
@RestController
@RequestMapping("/api/sandbox/pix/tentativas")
@SecurityRequirement(name = "bearerAuth")
public class TentativaController {

    private final PixPreflightService preflight;

    public TentativaController(PixPreflightService preflight) {
        this.preflight = preflight;
    }

    @Operation(summary = "Lista as minhas simulações, da mais recente à mais antiga")
    @GetMapping
    public List<PreflightPixResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return preflight.listar(UsuarioAtual.id(jwt));
    }

    @Operation(summary = "Consulta a decisão gravada de uma simulação minha")
    @GetMapping("/{id}")
    public PreflightPixResponse consultar(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return preflight.consultar(id, UsuarioAtual.id(jwt));
    }

    @Operation(summary = "Grava ou apaga a observação (texto livre) de uma simulação minha")
    @PatchMapping("/{id}")
    public PreflightPixResponse anotar(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                                       @Valid @RequestBody ObservacaoRequest req) {
        return preflight.anotar(id, UsuarioAtual.id(jwt), req.observacao());
    }

    @Operation(summary = "Exclui uma simulação minha")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        preflight.excluir(id, UsuarioAtual.id(jwt));
    }
}
