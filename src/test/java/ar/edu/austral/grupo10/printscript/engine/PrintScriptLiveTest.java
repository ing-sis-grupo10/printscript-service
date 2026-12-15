package ar.edu.austral.grupo10.printscript.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ar.edu.austral.grupo10.language.engine.Console;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PrintScriptLiveTest {

    // El orden es lo importante: lo que se imprime antes de un readInput tiene que verse antes.
    @Test
    void printsAndAsksInOrder() {
        List<String> events = new ArrayList<>();
        Console console =
                new Console() {
                    @Override
                    public void print(String line) {
                        events.add("imprime " + line);
                    }

                    @Override
                    public String read(String prompt) {
                        events.add("pide " + prompt);
                        return "Ana";
                    }
                };

        Optional<String> error =
                new PrintScriptEngine("test")
                        .run(
                                """
                                println("hola");
                                const name: string = readInput("nombre");
                                println("");
                                println("chau " + name);
                                println("ñandú");
                                """,
                                "1.1",
                                console);

        assertEquals(Optional.empty(), error);
        assertEquals(
                List.of(
                        "imprime hola",
                        "pide nombre",
                        "imprime ",
                        "imprime chau Ana",
                        "imprime ñandú"),
                events);
    }
}
