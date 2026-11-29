package br.com.pixseguro.web;

import br.com.pixseguro.domain.ConfirmacaoOutroCanal;
import br.com.pixseguro.domain.ProximoPasso;
import br.com.pixseguro.domain.Risco;
import br.com.pixseguro.domain.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class Dtos {

    private Dtos() {}

    public record ConsultaChaveRequest(@NotBlank @Size(max = 140) String chave) {}

    public record ConsultaChaveResponse(Risco risco, long totalDenuncias, Instant ultimaDenunciaEm,
                                        String mensagem, ProximoPasso proximoPasso) {}

    public record AnaliseMensagemRequest(@NotBlank @Size(max = 2000) String texto) {}

    /** Fonte consultada na base de conhecimento (url vazia quando não há link). */
    public record FonteDto(String id, String titulo, String fonte, String url, boolean oficial) {}

    public record AnaliseMensagemResponse(boolean iaDisponivel, String motor, Risco risco, Integer pontuacao,
                                          List<String> sinais, String dica, ProximoPasso proximoPasso,
                                          String aviso, List<FonteDto> fontes) {}

    /** {@code imagemArmazenada} é sempre false: o print é processado em memória e descartado. */
    public record AnaliseImagemResponse(boolean iaDisponivel, String motor, String textoExtraido, Risco risco,
                                        Integer pontuacao, List<String> sinais, String dica,
                                        ProximoPasso proximoPasso, boolean imagemArmazenada, String aviso,
                                        List<FonteDto> fontes) {}

    public record Pergunta(int id, String texto) {}

    public record AutodiagnosticoRequest(@NotNull @Size(min = 5, max = 5) List<@NotNull Boolean> respostas) {}

    public record AutodiagnosticoResponse(int pontuacao, Risco risco, List<String> recomendacoes,
                                          ProximoPasso proximoPasso) {}

    public record DecisaoRequest(@NotNull Risco risco, ConfirmacaoOutroCanal confirmacao) {}

    public record DecisaoResponse(ProximoPasso proximoPasso, String orientacao) {}

    public record DenunciaRequest(@NotBlank @Size(max = 140) String chave, @Size(max = 500) String descricao,
                                  boolean jaFezPix) {}

    public record DenunciaResponse(long totalDenunciasChave, Risco risco, boolean alertaPublicado,
                                   ProximoPasso proximoPasso, List<String> orientacoes, Long denunciaId) {}

    /** Todos os campos descrevem uma tentativa fictícia; nunca representam uma ordem de pagamento real. */
    public record PreflightPixRequest(
            @NotNull @DecimalMin(value = "0.01", message = "O valor deve ser positivo") BigDecimal valor,
            @NotBlank @Size(max = 140) String chave,
            @NotBlank @Size(max = 120) String nomeEsperado,
            @NotBlank @Size(max = 120) String nomeRecebedor,
            boolean novoDestinatario,
            boolean dispositivoConfiavel,
            boolean valorForaDoPerfil,
            @Size(max = 2000) String mensagemSuspeita) {}

    public record SinalRisco(String codigo, String origem, int pontos, String explicacao) {}

    public record PreflightPixResponse(String tentativaId, Risco risco, int pontuacao,
                                       DecisaoPreflight decisao, boolean transferenciaExecutada,
                                       List<SinalRisco> sinais, List<String> recomendacoes,
                                       Instant criadaEm, String aviso, String observacao) {}

    public record CenarioDemo(String id, String nome, String descricao, PreflightPixRequest solicitacao) {}

    // ---- Autenticacao e usuarios ------------------------------------------------------------

    public record RegistroRequest(
            @NotBlank @Size(max = 120) String nome,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72, message = "A senha deve ter de 8 a 72 caracteres") String senha) {}

    public record LoginRequest(@NotBlank @Email @Size(max = 254) String email,
                               @NotBlank @Size(max = 72) String senha) {}

    public record TokenResponse(String accessToken, String tokenType, long expiresIn) {}

    /** Nunca inclui a senha nem o hash dela. */
    public record UsuarioResponse(Long id, String nome, String email, Instant criadoEm) {
        public static UsuarioResponse de(Usuario u) {
            return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail(), u.getCriadoEm());
        }
    }

    /** Para trocar a senha, informe senhaAtual e novaSenha juntas; para so mudar o nome, omita as duas. */
    public record AtualizaUsuarioRequest(
            @NotBlank @Size(max = 120) String nome,
            @Size(max = 72) String senhaAtual,
            @Size(min = 8, max = 72, message = "A senha deve ter de 8 a 72 caracteres") String novaSenha) {}

    // ---- Alertas (denuncias) e transacoes simuladas: leitura e edicao ----------------------------

    /** A chave Pix em si nunca e guardada nem devolvida: so o hash dela existe no banco. */
    public record DenunciaDetalhe(Long id, String descricao, boolean jaFezPix, Instant criadaEm) {}

    public record AtualizaDenunciaRequest(@Size(max = 500) String descricao, boolean jaFezPix) {}

    public record ObservacaoRequest(@Size(max = 300) String observacao) {}

    public enum DecisaoPreflight {
        SEGUIR_COM_CAUTELA,
        PAUSAR_E_CONFIRMAR,
        NAO_CONFIRMAR_E_PEDIR_AJUDA
    }
}
