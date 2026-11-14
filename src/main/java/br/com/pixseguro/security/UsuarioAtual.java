package br.com.pixseguro.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** Descobre quem esta logado a partir do JWT (o "subject" do token e o id do usuario). */
public final class UsuarioAtual {

    private UsuarioAtual() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
