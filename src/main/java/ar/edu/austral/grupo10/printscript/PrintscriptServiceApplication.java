package ar.edu.austral.grupo10.printscript;

import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.printscript.engine.PrintScriptEngine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.PropertySource;

// El servicio solo declara su engine: los endpoints, la validación de los pedidos y los errores
// del contrato los pone language-core.
@SpringBootApplication
@PropertySource("classpath:printscript-version.properties")
public class PrintscriptServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PrintscriptServiceApplication.class, args);
    }

    // printscript.version la completa el build con la versión de la librería de printscript.
    @Bean
    LanguageEngine printScriptEngine(@Value("${printscript.version}") String printscriptVersion) {
        return new PrintScriptEngine(printscriptVersion);
    }
}
