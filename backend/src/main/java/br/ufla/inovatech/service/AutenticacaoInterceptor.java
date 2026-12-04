package br.ufla.inovatech.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

@Component
public class AutenticacaoInterceptor implements HandlerInterceptor {

    private final TokenService tokenService;

    public AutenticacaoInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (CorsUtils.isPreFlightRequest(request)) return true;
        if (tokenService.tokenValido(Sanitizer.token(request.getHeader("Authorization")))) return true;

        response.sendError(HttpStatus.UNAUTHORIZED.value(), "Sessão inválida ou encerrada por inatividade");
        return false;
    }
}
