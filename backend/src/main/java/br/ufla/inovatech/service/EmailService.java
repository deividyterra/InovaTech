package br.ufla.inovatech.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

//envia os e-mails do sistema em segundo plano. Assim a resposta da API não espera o servidor de e-mail e não muda,
//nem no status nem no tempo, conforme o e-mail pedido exista ou não no cadastro.
@Service
public class EmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String remetente;
    private final boolean senhaPendente;

    //recebe o cliente de e-mail, o remetente (email.remetente no application.properties) e os dados de login no SMTP.
    public EmailService(JavaMailSender mailSender,
                        @Value("${email.remetente:}") String remetente,
                        @Value("${spring.mail.password:}") String senha,
                        @Value("${spring.mail.properties.mail.smtp.auth:false}") boolean exigeLogin) {
        this.mailSender = mailSender;
        this.remetente = remetente == null ? "" : remetente.trim();
        this.senhaPendente = exigeLogin && (senha == null || senha.isBlank());
    }

    //informa se o envio está configurado: precisa do remetente e, quando o SMTP exige login, da senha.
    public boolean configurado() {
        return !remetente.isBlank() && !senhaPendente;
    }

    //envia ao usuário o código de recuperação de senha. Uma falha no envio fica registrada no log, sem o e-mail completo.
    @Async
    public void enviarCodigoRecuperacao(String destino, String nome, String codigo, long minutosValidade) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(destino);
        mensagem.setSubject("Padre Bueno - Código de recuperação de senha");
        mensagem.setText("Olá, " + nome + ".\n\n"
                + "Recebemos um pedido para redefinir a sua senha no sistema do Padre Bueno.\n\n"
                + "Seu código de verificação é: " + codigo + "\n\n"
                + "Ele é válido por " + minutosValidade + " minutos e só pode ser usado uma vez.\n"
                + "Caso não tenha solicitado, ignore este e-mail: a sua senha continua a mesma.");
        try {
            mailSender.send(mensagem);
            LOGGER.info("Código de recuperação de senha enviado para {}", mascarar(destino));
        } catch (MailException e) {
            LOGGER.error("Não foi possível enviar o código de recuperação de senha para {}", mascarar(destino), e);
        }
    }

    //esconde parte do e-mail no log, mantendo só o começo e o domínio (LGPD).
    private String mascarar(String email) {
        int arroba = email.indexOf('@');
        if (arroba <= 1) {
            return "***" + (arroba >= 0 ? email.substring(arroba) : "");
        }
        return email.charAt(0) + "***" + email.substring(arroba);
    }
}
