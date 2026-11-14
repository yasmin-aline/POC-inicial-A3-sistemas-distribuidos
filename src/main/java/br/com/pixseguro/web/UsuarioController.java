package br.com.pixseguro.web;

import br.com.pixseguro.security.UsuarioAtual;
import br.com.pixseguro.service.UsuarioService;
import br.com.pixseguro.web.Dtos.AtualizaUsuarioRequest;
import br.com.pixseguro.web.Dtos.UsuarioResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** CRUD da propria conta: cada pessoa so enxerga e altera o proprio usuario. */
@RestController
@RequestMapping("/api/usuarios/eu")
@SecurityRequirement(name = "bearerAuth")
public class UsuarioController {

    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @Operation(summary = "Dados da conta logada")
    @GetMapping
    public UsuarioResponse consultar(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioResponse.de(usuarios.buscar(UsuarioAtual.id(jwt)));
    }

    @Operation(summary = "Altera o nome e, se informar senhaAtual e novaSenha, a senha")
    @PutMapping
    public UsuarioResponse atualizar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AtualizaUsuarioRequest req) {
        return UsuarioResponse.de(usuarios.atualizar(UsuarioAtual.id(jwt), req.nome(), req.senhaAtual(), req.novaSenha()));
    }

    @Operation(summary = "Exclui a conta; as transações simuladas dela também são apagadas")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@AuthenticationPrincipal Jwt jwt) {
        usuarios.excluir(UsuarioAtual.id(jwt));
    }
}
