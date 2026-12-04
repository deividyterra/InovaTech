package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.UsuarioTokenDTO;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class TokenService {

    private static final String ISSUER = "inovatech";
    private static final String CLAIM_PERFIL = "perfil";

    private final SecretKey chave;
    private final Duration expiracao;
    private final SessaoService sessaoService;

    //carrega a chave secreta e o tempo de expiração do token.
    public TokenService(
            @Value("${jwt.secret}") String chaveSecreta,
            @Value("${jwt.expiracao-minutos}") long expiracaoMinutos,
            SessaoService sessaoService) {

        byte[] bytes = chaveSecreta.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("jwt.secret deve ter pelo menos 32 caracteres (256 bits).");
        }
        this.chave = Keys.hmacShaKeyFor(bytes);
        this.expiracao = Duration.ofMinutes(expiracaoMinutos);
        this.sessaoService = sessaoService;
    }

    //gera o token assinado com o id e o perfil do usuário.
    public String gerarToken(Integer id, String perfil) {
        if (id == null) {
            throw new IllegalArgumentException("O id do usuário é obrigatório.");
        }
        if (perfil == null || perfil.isBlank()) {
            throw new IllegalArgumentException("O perfil do usuário é obrigatório.");
        }

        Instant agora = Instant.now();

        return Jwts.builder()
                .issuer(ISSUER)
                .id(sessaoService.iniciar())
                .subject(id.toString())
                .claim(CLAIM_PERFIL, perfil)
                .issuedAt(Date.from(agora))
                .expiration(Date.from(agora.plus(expiracao)))
                .signWith(chave)
                .compact();
    }

    //valida o token e retorna o id e o perfil do usuário.
    public UsuarioTokenDTO extrairUsuario(String token) {
        Claims claims = validar(token);

        String perfil = claims.get(CLAIM_PERFIL, String.class);
        if (perfil == null || perfil.isBlank()) {
            throw new TokenInvalidoException("Token não contém um perfil válido.");
        }

        try {
            return new UsuarioTokenDTO(Integer.valueOf(claims.getSubject()), perfil);
        } catch (NumberFormatException e) {
            throw new TokenInvalidoException("Token não contém um usuário válido.", e);
        }
    }

    //retorna só o perfil do usuário a partir do token.
    public String extrairPerfil(String token) {
        return extrairUsuario(token).perfil();
    }

    //encerra a sessão vinculada ao token.
    public void encerrarSessao(String token) {
        sessaoService.encerrar(validar(token).getId());
    }

    //confere a assinatura, a validade e a sessão do token.
    private Claims validar(String token) {
        if (token == null || token.isBlank()) {
            throw new TokenInvalidoException("Token não informado.");
        }

        String jwt = Sanitizer.token(token);
        if (jwt == null) {
            throw new TokenInvalidoException("Token mal formado.");
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(chave)
                    .requireIssuer(ISSUER)
                    .build()
                    .parseSignedClaims(jwt)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new TokenInvalidoException("Token inválido ou expirado.", e);
        }

        if (!sessaoService.renovar(claims.getId())) {
            throw new TokenInvalidoException("Sessão encerrada.");
        }
        return claims;
    }

    //informa se o token é válido sem lançar exceção.
    public boolean tokenValido(String token) {
        try {
            validar(token);
            return true;
        } catch (TokenInvalidoException e) {
            return false;
        }
    }
}
