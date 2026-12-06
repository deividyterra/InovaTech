package br.ufla.inovatech.service.cases;

import br.ufla.inovatech.testeCaixaPreta.BaseTeste;
import br.ufla.inovatech.testeCaixaPreta.DbUtils;
import br.ufla.inovatech.testeCaixaPreta.ServidorSmtpFalso;
import io.restassured.RestAssured;
import io.restassured.config.HeaderConfig;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

//testes de caixa-preta da recuperação de senha: o usuário pede o código, recebe o e-mail (num servidor SMTP falso
//que a suíte sobe), valida o código e cadastra uma nova senha, sem estar logado.
public class RecuperacaoSenhaAPICasoTeste extends BaseTeste {

    private static final Logger LOGGER = Logger.getLogger(RecuperacaoSenhaAPICasoTeste.class.getName());
    private static final String caminho = "/usuario/recuperar-senha";
    private static final String remetente = "nao-responda@inovatech.test";
    private static final String senhaOriginal = "Teste@123";
    private static final String novaSenha = "NovaSenha@2026";
    private static final String emailNaoCadastrado = "naocadastrado@recuperacao.inovatech.com";
    private static final Pattern codigoSeisDigitos = Pattern.compile("\\b(\\d{6})\\b");
    private static final String[][] usuarios = {
            {"71428531076", "fluxo"},
            {"71428531157", "tentativas"},
            {"71428531238", "invalida"},
            {"71428531319", "reenvio"}
    };

    //os testes dependem de ler o e-mail enviado, o que só é possível quando a suíte sobe a API com o SMTP falso.
    @BeforeEach
    public void exigirServidorSmtpFalso(){
        Assumptions.assumeTrue(ServidorSmtpFalso.ativo(),
                "A recuperação de senha só é testada pela PipelineCompletaSuite, que sobe a API com o SMTP falso");
    }

    //remove os usuários criados nos testes.
    @Override
    @AfterEach
    public void TearDown(){
        for(String[] u : usuarios){
            removerUsuario(u[0], u[1]);
        }
        super.TearDown();
    }

    //retorna o nome de usuário de teste a partir do apelido.
    private String login(String apelido){
        return "recsenha" + apelido;
    }

    //retorna o e-mail de teste a partir do apelido.
    private String email(String apelido){
        return apelido + "@recuperacao.inovatech.com";
    }

    //apaga o usuário de teste com o cpf ou o apelido informados.
    private void removerUsuario(String cpf, String apelido){
        DbUtils.executar("DELETE FROM public.usuario WHERE cpf = ? OR login_usuario = ? OR email = ?", cpf, login(apelido), email(apelido));
    }

    //cadastra, com o token do administrador, o usuário de teste da posição informada e retorna o e-mail dele.
    private String criarUsuario(int posicao){
        String cpf = usuarios[posicao][0];
        String apelido = usuarios[posicao][1];
        removerUsuario(cpf, apelido);
        Map<String, String> corpo = Map.of(
                "nome", nome(apelido),
                "nomeUsuario", login(apelido),
                "email", email(apelido),
                "senha", senhaOriginal,
                "cpf", cpf,
                "perfil", "GARCOM");
        Response response = given().contentType("application/json").body(corpo).when().post("/usuario/cadastro").then().extract().response();
        assertEquals(200, response.statusCode(), "Não foi possível criar o usuário necessário para o teste");
        return email(apelido);
    }

    //retorna o nome completo do usuário de teste a partir do apelido.
    private String nome(String apelido){
        return "Usuario Recuperacao " + Character.toUpperCase(apelido.charAt(0)) + apelido.substring(1);
    }

    //monta uma requisição sem usuário logado, como acontece na tela de login.
    private RequestSpecification semLogin(){
        return given().config(RestAssured.config()
                        .headerConfig(HeaderConfig.headerConfig().overwriteHeadersWithName("Authorization")))
                .header("Authorization", "")
                .contentType("application/json");
    }

    //pede o envio do código de recuperação para o e-mail.
    private Response solicitar(String email){
        return semLogin().body(Map.of("email", email)).when().post(caminho + "/solicitar").then().extract().response();
    }

    //envia o código para validação.
    private Response validar(String email, String codigo){
        return semLogin().body(Map.of("email", email, "codigo", codigo)).when().post(caminho + "/validar").then().extract().response();
    }

    //envia a nova senha com o código recebido.
    private Response redefinir(String email, String codigo, String senha, String confirmacao){
        return semLogin().body(Map.of("email", email, "codigo", codigo, "novaSenha", senha, "confirmarSenha", confirmacao))
                .when().post(caminho + "/redefinir").then().extract().response();
    }

    //tenta entrar no sistema com o nome de usuário do apelido e a senha informada.
    private Response entrar(String apelido, String senha){
        return semLogin().body(Map.of("nomeUsuario", login(apelido), "senha", senha))
                .when().post("/usuario/login").then().extract().response();
    }

    //espera o e-mail de recuperação chegar ao destinatário e retorna o código de 6 dígitos que está nele.
    private String codigoRecebido(String email) throws Exception {
        ServidorSmtpFalso.Mensagem mensagem = ServidorSmtpFalso.aguardarMensagemPara(email, 10000);
        assertNotNull(mensagem, "O e-mail com o código não chegou ao usuário");
        Matcher codigo = codigoSeisDigitos.matcher(mensagem.email().getContent().toString());
        assertTrue(codigo.find(), "O e-mail não traz um código de 6 dígitos");
        return codigo.group(1);
    }

    //retorna outro código de 6 dígitos, diferente do recebido.
    private String codigoErrado(String codigo){
        return String.format("%06d", (Integer.parseInt(codigo) + 1) % 1_000_000);
    }

    //espera o tempo informado, dando chance de um e-mail indevido chegar.
    private void esperar(long milissegundos){
        try {
            Thread.sleep(milissegundos);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    //testa o caminho completo: pedir o código, receber o e-mail, validar, cadastrar a nova senha e entrar com ela.
    @Test
    public void recuperarSenhaPorEmail() throws Exception {
        Response response;
        ServidorSmtpFalso.Mensagem mensagem;
        MimeMessage email;
        String corpo;
        String destino;
        String codigo;

        LOGGER.info("Cria o usuário necessário para o teste");
        destino = criarUsuario(0);

        LOGGER.info("Usuário pede o código de recuperação sem estar logado");
        response = solicitar(destino.toUpperCase());
        assertEquals(204, response.statusCode(), "Não foi possível pedir o código de recuperação");

        LOGGER.info("Valida o e-mail recebido: destinatário, remetente, assunto, nome, código e validade");
        mensagem = ServidorSmtpFalso.aguardarMensagemPara(destino, 10000);
        assertNotNull(mensagem, "O e-mail de recuperação não foi enviado ao usuário");
        email = mensagem.email();
        assertEquals(remetente, mensagem.de(), "Remetente do envelope divergente");
        assertEquals(remetente, email.getFrom()[0].toString(), "Remetente do e-mail divergente");
        assertTrue(email.getSubject().contains("recuperação de senha"), "Assunto do e-mail divergente: " + email.getSubject());
        corpo = email.getContent().toString();
        assertTrue(corpo.contains(nome("fluxo")), "E-mail não traz o nome do usuário");
        assertTrue(corpo.contains("10 minutos"), "E-mail não informa a validade do código");
        codigo = codigoRecebido(destino);

        LOGGER.info("Usuário valida o código e cadastra a nova senha");
        assertEquals(204, validar(destino, codigo).statusCode(), "Código recebido por e-mail não foi aceito");
        response = redefinir(destino, codigo, novaSenha, novaSenha);
        assertEquals(204, response.statusCode(), "Não foi possível cadastrar a nova senha: " + response.asString());

        LOGGER.info("Valida que o usuário entra com a nova senha e não entra mais com a antiga");
        response = entrar("fluxo", novaSenha);
        assertEquals(200, response.statusCode(), "Usuário não entrou com a nova senha");
        assertFalse(response.jsonPath().getBoolean("trocarSenha"), "Usuário continua obrigado a trocar a senha");
        assertEquals(401, entrar("fluxo", senhaOriginal).statusCode(), "Senha antiga continua valendo");

        LOGGER.info("Tenta usar o mesmo código de novo e aguarda o erro");
        assertEquals(400, validar(destino, codigo).statusCode(), "Código já usado foi aceito de novo");
        assertEquals(400, redefinir(destino, codigo, senhaOriginal, senhaOriginal).statusCode(), "Código já usado trocou a senha de novo");
    }

    //testa o pedido para e-mail não cadastrado: a resposta é igual à de um e-mail cadastrado e nenhum e-mail é enviado.
    @Test
    public void solicitarCodigoParaEmailNaoCadastrado(){
        Response response;

        LOGGER.info("Garante que o e-mail não está cadastrado");
        DbUtils.executar("DELETE FROM public.usuario WHERE email = ?", emailNaoCadastrado);

        LOGGER.info("Pede o código para o e-mail não cadastrado e valida que a resposta não revela isso");
        response = solicitar(emailNaoCadastrado);
        assertEquals(204, response.statusCode(), "Resposta diferente para e-mail não cadastrado");
        assertEquals("", response.asString(), "Resposta para e-mail não cadastrado traz informações");

        LOGGER.info("Valida que nenhum e-mail foi enviado e que não há código para validar");
        assertNull(ServidorSmtpFalso.aguardarMensagemPara(emailNaoCadastrado, 2000), "E-mail enviado para endereço não cadastrado");
        assertEquals(400, validar(emailNaoCadastrado, "123456").statusCode(), "Código aceito para e-mail sem pedido");

        LOGGER.info("Tenta pedir o código com e-mail inválido e vazio e aguarda o erro");
        assertEquals(400, solicitar("email-invalido").statusCode(), "Pedido aceito com e-mail inválido");
        assertEquals(400, solicitar("").statusCode(), "Pedido aceito com e-mail vazio");
    }

    //testa o bloqueio do código depois de cinco tentativas erradas, sem trocar a senha.
    @Test
    public void codigoBloqueadoAposCincoTentativasErradas() throws Exception {
        String destino;
        String codigo;

        LOGGER.info("Cria o usuário, pede o código e lê o e-mail");
        destino = criarUsuario(1);
        assertEquals(204, solicitar(destino).statusCode(), "Não foi possível pedir o código de recuperação");
        codigo = codigoRecebido(destino);

        LOGGER.info("Erra o código cinco vezes e aguarda o erro em cada uma");
        for (int tentativa = 1; tentativa <= 5; tentativa++) {
            assertEquals(400, validar(destino, codigoErrado(codigo)).statusCode(), "Código errado aceito na tentativa " + tentativa);
        }

        LOGGER.info("Valida que, depois das cinco tentativas, nem o código certo é aceito");
        assertEquals(429, validar(destino, codigo).statusCode(), "Limite de tentativas não foi aplicado");
        assertEquals(400, validar(destino, codigo).statusCode(), "Código bloqueado voltou a valer");
        assertEquals(400, redefinir(destino, codigo, novaSenha, novaSenha).statusCode(), "Código bloqueado trocou a senha");

        LOGGER.info("Valida que a senha não mudou");
        assertEquals(200, entrar("tentativas", senhaOriginal).statusCode(), "Senha mudou sem um código válido");
    }

    //testa a nova senha com confirmação diferente, fraca e com código inválido, e que o código continua valendo depois.
    @Test
    public void redefinirSenhaInvalida() throws Exception {
        String destino;
        String codigo;

        LOGGER.info("Cria o usuário, pede o código e lê o e-mail");
        destino = criarUsuario(2);
        assertEquals(204, solicitar(destino).statusCode(), "Não foi possível pedir o código de recuperação");
        codigo = codigoRecebido(destino);

        LOGGER.info("Tenta cadastrar a nova senha com confirmação diferente, senha fraca e código inválido e aguarda o erro");
        assertEquals(400, redefinir(destino, codigo, novaSenha, "OutraSenha@1").statusCode(), "Senha trocada com confirmação diferente");
        assertEquals(400, redefinir(destino, codigo, "senhafraca", "senhafraca").statusCode(), "Senha fraca foi aceita");
        assertEquals(400, redefinir(destino, "12ab56", novaSenha, novaSenha).statusCode(), "Código fora do formato foi aceito");
        assertEquals(400, redefinir(destino, codigoErrado(codigo), novaSenha, novaSenha).statusCode(), "Código errado trocou a senha");
        assertEquals(200, entrar("invalida", senhaOriginal).statusCode(), "Senha mudou com tentativas inválidas");

        LOGGER.info("Cadastra a nova senha com o código certo, que continua valendo, e entra com ela");
        assertEquals(204, redefinir(destino, codigo, novaSenha, novaSenha).statusCode(), "Código válido não trocou a senha");
        assertEquals(200, entrar("invalida", novaSenha).statusCode(), "Usuário não entrou com a nova senha");
    }

    //testa um segundo pedido logo depois do primeiro: não chega outro e-mail e o código enviado continua valendo.
    @Test
    public void novoPedidoDentroDeUmMinutoNaoReenviaEmail() throws Exception {
        String destino;
        String codigo;

        LOGGER.info("Cria o usuário, pede o código e lê o e-mail");
        destino = criarUsuario(3);
        assertEquals(204, solicitar(destino).statusCode(), "Não foi possível pedir o código de recuperação");
        codigo = codigoRecebido(destino);

        LOGGER.info("Pede o código de novo logo em seguida e valida que nenhum outro e-mail chega");
        assertEquals(204, solicitar(destino).statusCode(), "Segundo pedido teve resposta diferente");
        esperar(2000);
        assertEquals(1, ServidorSmtpFalso.mensagensPara(destino).size(), "Outro e-mail foi enviado dentro de 1 minuto");

        LOGGER.info("Valida que o código do primeiro e-mail continua valendo");
        assertEquals(204, validar(destino, codigo).statusCode(), "Código do primeiro e-mail deixou de valer");
    }
}
