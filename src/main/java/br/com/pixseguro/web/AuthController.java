package br.com.pixseguro.web;

import br.com.pixseguro.security.JwtService;
import br.com.pixseguro.service.UsuarioService;
import br.com.pixseguro.web.Dtos.LoginRequest;
import br.com.pixseguro.web.Dtos.RegistroRequest;
import br.com.pixseguro.web.Dtos.TokenResponse;
import br.com.pixseguro.web.Dtos.UsuarioResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Unicas rotas da API que nao exigem token: criar conta e entrar. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioService usuarios;
    private final JwtService jwt;

    public AuthController(UsuarioService usuarios, JwtService jwt) {
        this.usuarios = usuarios;
        this.jwt = jwt;
    }

    @Operation(summary = "Cria uma conta (nome, e-mail e senha de 8 a 72 caracteres)")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse registrar(@Valid @RequestBody RegistroRequest req) {
        return UsuarioResponse.de(usuarios.registrar(req.nome(), req.email(), req.senha()));
    }

    @Operation(summary = "Entra com e-mail e senha e recebe um token JWT para o cabeçalho Authorization: Bearer")
    @PostMapping("/login")
    public TokenResponse entrar(@Valid @RequestBody LoginRequest req) {
        return jwt.emitir(usuarios.autenticar(req.email(), req.senha()));
    }
}
