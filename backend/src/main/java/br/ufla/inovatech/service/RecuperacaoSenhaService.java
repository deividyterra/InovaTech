package br.ufla.inovatech.service;

import br.ufla.inovatech.model.Usuario;
import br.ufla.inovatech.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RecuperacaoSenhaService {

    private static final long EXPIRACAO_SEGUNDOS = 600; // 10 minutos
    private static final int MAX_TENTATIVAS = 5;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final SecureRandom random = new SecureRandom();

    private final Map<String, CodigoOtp> codigosAtivos = new ConcurrentHashMap<>();

    public RecuperacaoSenhaService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
    }

    // Gera e envia o código de 6 dígitos para o e-mail informado.
    public void solicitarCodigo(String emailRaw) {
        String email = Sanitizer.email(emailRaw);
        Usuario usuario = usuarioRepository.findByEmail(email);

        if (usuario == null) {
            return;
        }

        String codigo = String.format("%06d", random.nextInt(1_000_000));
        Instant expiraEm = Instant.now().plusSeconds(EXPIRACAO_SEGUNDOS);

        codigosAtivos.put(email, new CodigoOtp(codigo, expiraEm, 0));
        enviarEmailCodigo(email, codigo);
    }

    // Confere se o código existe, não expirou e está correto.
    public void validarCodigo(String emailRaw, String codigo) {
        String email = Sanitizer.email(emailRaw);
        CodigoOtp entrada = codigosAtivos.get(email);

        if (entrada == null || Instant.now().isAfter(entrada.expiraEm())) {
            codigosAtivos.remove(email);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código inválido ou expirado.");
        }

        if (entrada.tentativas() >= MAX_TENTATIVAS) {
            codigosAtivos.remove(email);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Limite de tentativas excedido. Solicite um novo código.");
        }

        if (!entrada.codigo().equals(codigo)) {
            codigosAtivos.put(email, new CodigoOtp(entrada.codigo(), entrada.expiraEm(), entrada.tentativas() + 1));
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código incorreto.");
        }
    }

    // Valida o código novamente e salva a nova senha criptografada.
    public void redefinirSenha(String emailRaw, String codigo, String novaSenha, String confirmarSenha) {
        if (!novaSenha.equals(confirmarSenha)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A confirmação é diferente da nova senha.");
        }

        validarCodigo(emailRaw, codigo);

        String email = Sanitizer.email(emailRaw);
        Usuario usuario = usuarioRepository.findByEmail(email);
        if (usuario == null) {
            codigosAtivos.remove(email);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado.");
        }

        usuario.setSenha(passwordEncoder.encode(novaSenha));
        usuario.setTrocarSenha(false);
        usuarioRepository.save(usuario);

        codigosAtivos.remove(email);
    }

    private void enviarEmailCodigo(String destino, String codigo) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setTo(destino);
        mensagem.setSubject("Padre Bueno - Código de recuperação de senha");
        mensagem.setText(
                "Seu código de verificação é: " + codigo + "\n\n" +
                "Ele é válido por 10 minutos. Caso não tenha solicitado, ignore este e-mail."
        );
        mailSender.send(mensagem);
    }

    private record CodigoOtp(String codigo, Instant expiraEm, int tentativas) {
    }
}