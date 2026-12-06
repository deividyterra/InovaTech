package br.ufla.inovatech.service;

import br.ufla.inovatech.model.Usuario;
import br.ufla.inovatech.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

//recuperação de senha por código de 6 dígitos enviado ao e-mail do usuário: solicitar, validar e redefinir.
@Service
public class RecuperacaoSenhaService {

    private static final long EXPIRACAO_SEGUNDOS = 600; // 10 minutos
    private static final long INTERVALO_REENVIO_SEGUNDOS = 60;
    private static final int MAX_TENTATIVAS = 5;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom random = new SecureRandom();

    private final Map<String, CodigoOtp> codigosAtivos = new ConcurrentHashMap<>();

    //recebe o repositório de usuários, o codificador de senha e o serviço que envia os e-mails.
    public RecuperacaoSenhaService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    //gera o código de 6 dígitos e o envia, em segundo plano, ao e-mail do usuário. A resposta é a mesma para e-mail
    //cadastrado ou não, para não revelar quem tem cadastro. Um novo pedido dentro de 1 minuto não reenvia o e-mail
    //(o código já enviado continua valendo), para não encher a caixa do usuário.
    public void solicitarCodigo(String emailRaw) {
        if (!emailService.configurado()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O envio de e-mail não está configurado no servidor. Procure o administrador.");
        }

        String email = Sanitizer.email(emailRaw);
        Usuario usuario = usuarioRepository.findByEmail(email);

        if (usuario == null) {
            return;
        }

        Instant agora = Instant.now();
        CodigoOtp atual = codigosAtivos.get(email);
        if (atual != null && agora.isBefore(atual.geradoEm().plusSeconds(INTERVALO_REENVIO_SEGUNDOS))) {
            return;
        }

        String codigo = String.format("%06d", random.nextInt(1_000_000));
        codigosAtivos.put(email, new CodigoOtp(codigo, agora, agora.plusSeconds(EXPIRACAO_SEGUNDOS), 0));
        emailService.enviarCodigoRecuperacao(email, usuario.getNome(), codigo, EXPIRACAO_SEGUNDOS / 60);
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
            codigosAtivos.put(email, new CodigoOtp(entrada.codigo(), entrada.geradoEm(), entrada.expiraEm(), entrada.tentativas() + 1));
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

    //código enviado ao usuário, com a hora em que foi gerado, quando expira e quantas tentativas erradas já teve.
    private record CodigoOtp(String codigo, Instant geradoEm, Instant expiraEm, int tentativas) {
    }
}