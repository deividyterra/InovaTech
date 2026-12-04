package br.ufla.inovatech.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AutenticacaoInterceptor autenticacaoInterceptor;
    private final String[] origensPermitidas;

    //recebe o interceptor de autenticação e as origens liberadas no cors.
    public WebConfig(
            AutenticacaoInterceptor autenticacaoInterceptor,
            @Value("${cors.origens-permitidas}") String[] origensPermitidas) {
        this.autenticacaoInterceptor = autenticacaoInterceptor;
        this.origensPermitidas = origensPermitidas;
    }

    //aplica a autenticação em todas as rotas, exceto login e erro.
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(autenticacaoInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/usuario/login", "/error");
    }

    //libera o acesso do frontend pelas origens, métodos e cabeçalhos permitidos.
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(origensPermitidas)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type")
                .maxAge(3600);
    }
}
