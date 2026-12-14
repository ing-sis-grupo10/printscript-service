package ar.edu.austral.grupo10.printscript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PrintScriptEngineInfoTest {

    @Autowired private LanguageEngine engine;

    // implementationVersion la completa el build con printscriptVersion: si el reemplazo no se
    // hiciera, llegaría el texto "${printscriptVersion}".
    @Test
    void implementationVersionComesFromTheBuild() {
        assertTrue(
                engine.info().implementationVersion().matches("\\d+\\.\\d+\\.\\d+"),
                engine.info().implementationVersion());
    }

    @Test
    void latestVersionIsTheDefault() {
        assertEquals("printscript", engine.info().language());
        assertEquals("1.1", engine.info().defaultVersion());
    }

    @Test
    void filesUseThePrintScriptExtension() {
        assertEquals("ps", engine.info().extension());
    }
}
