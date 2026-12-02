package br.com.imbazzu.frontSpring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.MimeMappings;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.server.servlet.ConfigurableServletWebServerFactory;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class FrontSpringApplication {

	public static void main(String[] args) {
		SpringApplication.run(FrontSpringApplication.class, args);
	}

	@Bean
	WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> tipoMimeManifesto() {
		return factory -> {
			MimeMappings mapeamentos = new MimeMappings();
			mapeamentos.add("webmanifest", "application/manifest+json");
			factory.addMimeMappings(mapeamentos);
		};
	}

}
