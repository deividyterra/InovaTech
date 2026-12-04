package br.ufla.inovatech.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Set;

@Component
public class AutenticacaoInterceptor implements HandlerInterceptor {

    private static final Set<String> ROTAS_PUBLICAS_POST = Set.of(
            "/usuario/login",
            "/usuario/recuperar-senha/solicitar",
            "/usuario/recuperar-senha/validar",
            "/usuario/recuperar-senha/redefinir",
            "/api/usuario/login",
            "/api/usuario/recuperar-senha/solicitar",
            "/api/usuario/recuperar-senha/validar",
            "/api/usuario/recuperar-senha/redefinir"
    );

    private final TokenService tokenService;

    // recebe o serviço de token usado na validação.
    public AutenticacaoInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    // bloqueia com 401 as requisições sem token válido ou com sessão encerrada, exceto rotas públicas.
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (CorsUtils.isPreFlightRequest(request)) return true;

        String path = request.getRequestURI();
        if ("POST".equalsIgnoreCase(request.getMethod()) && ROTAS_PUBLICAS_POST.contains(path)) {
            return true;
        }

        if (tokenService.tokenValido(Sanitizer.token(request.getHeader("Authorization")))) return true;

        response.sendError(HttpStatus.UNAUTHORIZED.value(), "Sessão inválida ou encerrada por inatividade");
        return false;
    }
}