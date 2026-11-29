package br.com.pixseguro.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Limites de uso por IP (por minuto; 0 desliga):
 * a analise de print gasta cota da IA, e o cadastro/login precisam de protecao contra forca bruta.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private static final long UM_MINUTO_MS = 60_000;

    private final int limiteImagem;
    private final int limiteAuth;

    public WebConfig(@Value("${pixseguro.limite-imagem-por-minuto:10}") int limiteImagem,
                     @Value("${pixseguro.limite-auth-por-minuto:10}") int limiteAuth) {
        this.limiteImagem = limiteImagem;
        this.limiteAuth = limiteAuth;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LimiteRequisicoesInterceptor(
                        new LimitadorDeRequisicoes(limiteImagem, UM_MINUTO_MS, System::currentTimeMillis),
                        "Muitas análises seguidas. Aguarde um minuto e tente de novo."))
                .addPathPatterns("/api/mensagens/analise-imagem", "/api/dossie");
        registry.addInterceptor(new LimiteRequisicoesInterceptor(
                        new LimitadorDeRequisicoes(limiteAuth, UM_MINUTO_MS, System::currentTimeMillis),
                        "Muitas tentativas seguidas. Aguarde um minuto e tente de novo."))
                .addPathPatterns("/api/auth/login", "/api/auth/register");
    }
}
