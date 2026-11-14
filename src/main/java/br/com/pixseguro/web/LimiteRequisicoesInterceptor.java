package br.com.pixseguro.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.web.servlet.HandlerInterceptor;

/** Responde 429 (com Retry-After) quando um IP passa do limite de requisicoes por minuto. */
public class LimiteRequisicoesInterceptor implements HandlerInterceptor {

    private final LimitadorDeRequisicoes limitador;
    private final String mensagem;

    public LimiteRequisicoesInterceptor(LimitadorDeRequisicoes limitador, String mensagem) {
        this.limitador = limitador;
        this.mensagem = mensagem;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (limitador.permitir(request.getRemoteAddr())) {
            return true;
        }
        response.setStatus(429);
        response.setHeader("Retry-After", "60");
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":429,\"title\":\"Too Many Requests\",\"detail\":\"" + mensagem + "\"}");
        return false;
    }
}
