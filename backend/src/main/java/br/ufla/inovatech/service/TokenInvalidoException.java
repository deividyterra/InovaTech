package br.ufla.inovatech.service;

/**
 * Lançada quando o token está ausente, mal formado, com assinatura inválida ou expirado.
 */
public class TokenInvalidoException extends RuntimeException {

    //cria a exceção com a mensagem do erro.
    public TokenInvalidoException(String mensagem) {
        super(mensagem);
    }

    //cria a exceção com a mensagem e a causa do erro.
    public TokenInvalidoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
