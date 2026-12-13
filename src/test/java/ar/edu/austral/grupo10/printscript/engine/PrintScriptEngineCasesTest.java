package ar.edu.austral.grupo10.printscript.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ar.edu.austral.grupo10.language.engine.Rule;
import ar.edu.austral.grupo10.language.engine.Rules;
import ar.edu.austral.grupo10.language.rules.RuleResolver;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

// Mismo formato que el TCK de PrintScript: src/test/resources/cases/<operación>/<versión>/<caso>/
// con input.ps, opcionalmente rules.json (lint y format) o inputs.json (execute), y expected.json
// (o expected.ps en format). Para agregar un caso alcanza con crear la carpeta.
//
// Las reglas pasan por RuleResolver, igual que en el servicio: las que no están en rules.json
// toman su valor por defecto.
class PrintScriptEngineCasesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final PrintScriptEngine engine = new PrintScriptEngine("test");

    static Stream<Arguments> validateCases() throws IOException, URISyntaxException {
        return cases("validate");
    }

    static Stream<Arguments> lintCases() throws IOException, URISyntaxException {
        return cases("lint");
    }

    static Stream<Arguments> formatCases() throws IOException, URISyntaxException {
        return cases("format");
    }

    static Stream<Arguments> executeCases() throws IOException, URISyntaxException {
        return cases("execute");
    }

    @ParameterizedTest(name = "{0} - {1}")
    @MethodSource("validateCases")
    void validates(String version, String name, Path folder) throws IOException {
        assertJson(folder, engine.validate(input(folder), version));
    }

    @ParameterizedTest(name = "{0} - {1}")
    @MethodSource("lintCases")
    void lints(String version, String name, Path folder) throws IOException {
        Rules rules = RuleResolver.resolve(engine.lintRules(version), rules(folder));
        assertJson(folder, engine.lint(input(folder), version, rules));
    }

    @ParameterizedTest(name = "{0} - {1}")
    @MethodSource("formatCases")
    void formats(String version, String name, Path folder) throws IOException {
        Rules rules = RuleResolver.resolve(engine.formatRules(version), rules(folder));
        assertEquals(
                Files.readString(folder.resolve("expected.ps"), StandardCharsets.UTF_8),
                engine.format(input(folder), version, rules));
    }

    @ParameterizedTest(name = "{0} - {1}")
    @MethodSource("executeCases")
    void executes(String version, String name, Path folder) throws IOException {
        Path inputsFile = folder.resolve("inputs.json");
        List<String> inputs =
                Files.exists(inputsFile)
                        ? JSON.readValue(inputsFile.toFile(), new TypeReference<List<String>>() {})
                        : List.of();
        assertJson(folder, engine.execute(input(folder), version, inputs));
    }

    private static Stream<Arguments> cases(String operation)
            throws IOException, URISyntaxException {
        Path root =
                Path.of(
                        PrintScriptEngineCasesTest.class
                                .getResource("/cases/" + operation)
                                .toURI());
        List<Arguments> cases = new ArrayList<>();
        try (Stream<Path> versions = Files.list(root)) {
            for (Path versionFolder : versions.sorted().toList()) {
                try (Stream<Path> folders = Files.list(versionFolder)) {
                    folders.sorted()
                            .forEach(
                                    folder ->
                                            cases.add(
                                                    Arguments.of(
                                                            versionFolder.toFile().getName(),
                                                            folder.toFile().getName(),
                                                            folder)));
                }
            }
        }
        return cases.stream();
    }

    private static String input(Path folder) throws IOException {
        return Files.readString(folder.resolve("input.ps"), StandardCharsets.UTF_8);
    }

    private static List<Rule> rules(Path folder) {
        Path file = folder.resolve("rules.json");
        return Files.exists(file)
                ? JSON.readValue(file.toFile(), new TypeReference<List<Rule>>() {})
                : List.of();
    }

    // Compara como JSON (lo que ve el cliente), no como texto.
    private static void assertJson(Path folder, Object actual) {
        assertEquals(
                JSON.readTree(folder.resolve("expected.json").toFile()), JSON.valueToTree(actual));
    }
}
