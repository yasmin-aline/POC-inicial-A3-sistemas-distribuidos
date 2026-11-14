package br.com.pixseguro.service;

import br.com.pixseguro.domain.Usuario;
import br.com.pixseguro.domain.UsuarioRepository;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Cadastro, login e CRUD da propria conta. */
@Service
public class UsuarioService {

    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;
    /** Usado quando o e-mail nao existe, para o login demorar igual e nao revelar quais e-mails tem conta. */
    private final String hashFalso;

    public UsuarioService(UsuarioRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
        this.hashFalso = encoder.encode("senha-falsa-para-igualar-o-tempo");
    }

    @Transactional
    public Usuario registrar(String nome, String email, String senha) {
        String emailNormalizado = normalizar(email);
        if (repo.existsByEmail(emailNormalizado)) {
            throw emailJaCadastrado();
        }
        try {
            return repo.saveAndFlush(new Usuario(nome.trim(), emailNormalizado, encoder.encode(senha)));
        } catch (DataIntegrityViolationException e) {
            throw emailJaCadastrado(); // dois cadastros iguais ao mesmo tempo
        }
    }

    @Transactional(readOnly = true)
    public Usuario autenticar(String email, String senha) {
        Optional<Usuario> usuario = repo.findByEmail(normalizar(email));
        boolean senhaConfere = encoder.matches(senha, usuario.map(Usuario::getSenhaHash).orElse(hashFalso));
        if (usuario.isEmpty() || !senhaConfere) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha incorretos.");
        }
        return usuario.get();
    }

    @Transactional(readOnly = true)
    public Usuario buscar(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
    }

    @Transactional
    public Usuario atualizar(Long id, String nome, String senhaAtual, String novaSenha) {
        Usuario usuario = buscar(id);
        boolean trocaSenha = novaSenha != null && !novaSenha.isBlank();
        if (trocaSenha) {
            if (senhaAtual == null || senhaAtual.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Informe a senha atual para trocar a senha.");
            }
            if (!encoder.matches(senhaAtual, usuario.getSenhaHash())) {
                // 403 e nao 401: o token esta valido, so a confirmacao da senha esta errada.
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Senha atual incorreta.");
            }
            usuario.alterarSenhaHash(encoder.encode(novaSenha));
        }
        usuario.alterarNome(nome.trim());
        return usuario;
    }

    /** Apaga a conta. As transacoes simuladas dela saem junto; os alertas ficam sem dono (regra do banco). */
    @Transactional
    public void excluir(Long id) {
        repo.delete(buscar(id));
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException emailJaCadastrado() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma conta com esse e-mail.");
    }
}
