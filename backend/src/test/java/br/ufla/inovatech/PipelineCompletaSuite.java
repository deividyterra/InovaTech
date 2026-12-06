package br.ufla.inovatech;

import br.ufla.inovatech.testeCaixaPreta.ServidorSmtpFalso;
import org.junit.platform.suite.api.AfterSuite;
import org.junit.platform.suite.api.BeforeSuite;
import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeClassNamePatterns;
import org.junit.platform.suite.api.SelectPackages;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.util.logging.Logger;

@Suite
@SuiteDisplayName("InovaTech - pipeline completa de testes")
@SelectPackages("br.ufla.inovatech")
@IncludeClassNamePatterns(".*(Test|Tests|CasoTeste)$")
// Ordem fixa pelo nome completo da classe: contexto e unitários primeiro, depois os de caixa-preta (service.cases).
@ConfigurationParameter(key = "junit.jupiter.testclass.order.default",
        value = "org.junit.jupiter.api.ClassOrderer$ClassName")
public class PipelineCompletaSuite {

    private static final Logger LOGGER = Logger.getLogger(PipelineCompletaSuite.class.getName());
    private static final String PROPRIEDADE_URL = "api.url";

    private static ConfigurableApplicationContext api;

    //sobe a API numa porta livre, a não ser que uma api.url já tenha sido informada. Os e-mails da API vão para um
    //servidor SMTP falso, para os testes conferirem o que foi enviado.
    @BeforeSuite
    static void subirApi() throws IOException {
        String urlInformada = System.getProperty(PROPRIEDADE_URL);
        if (urlInformada != null && !urlInformada.isBlank()) {
            LOGGER.info("Usando a API já em execução em " + urlInformada);
            return;
        }

        int portaSmtp = ServidorSmtpFalso.iniciar();
        LOGGER.info("Subindo a API para os testes de caixa-preta, com e-mails enviados ao SMTP falso na porta " + portaSmtp);
        api = new SpringApplicationBuilder(InovatechApplication.class)
                .run("--server.port=0",
                        "--spring.mail.host=" + ServidorSmtpFalso.host(),
                        "--spring.mail.port=" + portaSmtp,
                        "--spring.mail.username=",
                        "--spring.mail.password=",
                        "--spring.mail.properties.mail.smtp.auth=false",
                        "--spring.mail.properties.mail.smtp.starttls.enable=false",
                        "--email.remetente=nao-responda@inovatech.test");

        int porta = ((WebServerApplicationContext) api).getWebServer().getPort();
        System.setProperty(PROPRIEDADE_URL, "http://localhost:" + porta);
        LOGGER.info("API no ar em http://localhost:" + porta);
    }

    //derruba a API e o servidor SMTP falso que a suíte subiu.
    @AfterSuite
    static void derrubarApi() {
        if (api != null) {
            api.close();
            api = null;
            System.clearProperty(PROPRIEDADE_URL);
        }
        ServidorSmtpFalso.parar();
    }
}
