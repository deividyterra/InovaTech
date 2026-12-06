package br.ufla.inovatech;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

//ponto de entrada da API do InovaTech. O @EnableAsync permite enviar os e-mails em segundo plano.
@SpringBootApplication
@EnableAsync
public class InovatechApplication {

	public static void main(String[] args) {
		SpringApplication.run(InovatechApplication.class, args);
	}

}

