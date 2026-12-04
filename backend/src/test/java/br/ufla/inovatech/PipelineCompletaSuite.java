package br.ufla.inovatech;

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

    //sobe a API numa porta livre, a não ser que uma api.url já tenha sido informada.
    @BeforeSuite
    static void subirApi() {
        String urlInformada = System.getProperty(PROPRIEDADE_URL);
        if (urlInformada != null && !urlInformada.isBlank()) {
            LOGGER.info("Usando a API já em execução em " + urlInformada);
            return;
        }

        LOGGER.info("Subindo a API para os testes de caixa-preta...");
        api = new SpringApplicationBuilder(InovatechApplication.class)
                .run("--server.port=0");

        int porta = ((WebServerApplicationContext) api).getWebServer().getPort();
        System.setProperty(PROPRIEDADE_URL, "http://localhost:" + porta);
        LOGGER.info("API no ar em http://localhost:" + porta);
    }

    //derruba a API que a suíte subiu.
    @AfterSuite
    static void derrubarApi() {
        if (api != null) {
            api.close();
            api = null;
            System.clearProperty(PROPRIEDADE_URL);
        }
    }
}
