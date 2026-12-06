package br.ufla.inovatech;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class InovatechApplication {

	public static void main(String[] args) {
		SpringApplication.run(InovatechApplication.class, args);
	}

}

