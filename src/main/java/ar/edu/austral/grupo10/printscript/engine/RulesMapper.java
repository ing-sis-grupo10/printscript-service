package ar.edu.austral.grupo10.printscript.engine;

import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import printscript.analyzer.AnalyzerRules.IdentifierCase;
import printscript.analyzer.rules.IdentifierCaseRule;
import printscript.analyzer.rules.LintRule;
import printscript.analyzer.rules.PrintlnArgumentRule;
import printscript.analyzer.rules.ReadInputArgumentRule;
import printscript.common.Version;
import printscript.formatter.FormattingRules;

/**
 * Las reglas de PrintScript: el catálogo de cada versión y su traducción a las librerías. Los
 * nombres y los valores por defecto son los mismos que usa el archivo de configuración de
 * PrintScript, así una regla que no se envía se comporta igual que sin configuración.
 *
 * <p>language-core valida las reglas contra el catálogo antes de llamar al engine, así que acá
 * nunca llega una regla desconocida ni un valor de otro tipo.
 */
final class RulesMapper {

    static final String IDENTIFIER_FORMAT = "identifier_format";
    static final String PRINTLN_ARGUMENT = "println_identifier_or_literal_only";
    static final String READ_INPUT_ARGUMENT = "read_input_identifier_or_literal_only";

    static final String SPACE_BEFORE_COLON = "declaration_space_before_colon";
    static final String SPACE_AFTER_COLON = "declaration_space_after_colon";
    static final String SPACE_BEFORE_EQUALS = "assignment_space_before_equals";
    static final String SPACE_AFTER_EQUALS = "assignment_space_after_equals";
    static final String SINGLE_SPACE = "single_space_separation";
    static final String PRINTLN_NEW_LINES = "println_new_lines_after_call";
    static final String IF_BRACE_SAME_LINE = "if_brace_same_line";
    static final String IF_INDENT_SIZE = "if_indent_size";

    private static final String CAMEL_CASE = "camel_case";
    private static final String SNAKE_CASE = "snake_case";
    private static final int MAX_PRINTLN_NEW_LINES = 2;
    private static final FormattingRules DEFAULTS = FormattingRules.defaults();

    private RulesMapper() {}

    static List<RuleDefinition> lintCatalog(Version version) {
        List<RuleDefinition> catalog = new ArrayList<>();
        catalog.add(
                RuleDefinition.oneOf(
                        IDENTIFIER_FORMAT,
                        "Formato de los nombres de variables",
                        true,
                        List.of(CAMEL_CASE, SNAKE_CASE),
                        CAMEL_CASE));
        catalog.add(
                RuleDefinition.flag(
                        PRINTLN_ARGUMENT,
                        "println solo recibe un identificador o un literal, no una expresión",
                        true));
        if (version == Version.V1_1) {
            catalog.add(
                    RuleDefinition.flag(
                            READ_INPUT_ARGUMENT,
                            "readInput solo recibe un identificador o un literal, no una expresión",
                            true));
        }
        return List.copyOf(catalog);
    }

    // Las reglas de espacios desactivadas no tocan el código: dejan el espacio como estaba.
    static List<RuleDefinition> formatCatalog(Version version) {
        List<RuleDefinition> catalog = new ArrayList<>();
        catalog.add(
                RuleDefinition.bool(
                        SPACE_BEFORE_COLON,
                        "Espacio antes de ':' en una declaración",
                        false,
                        false));
        catalog.add(
                RuleDefinition.bool(
                        SPACE_AFTER_COLON,
                        "Espacio después de ':' en una declaración",
                        false,
                        true));
        catalog.add(
                RuleDefinition.bool(
                        SPACE_BEFORE_EQUALS,
                        "Espacio antes de '=' en una asignación",
                        false,
                        true));
        catalog.add(
                RuleDefinition.bool(
                        SPACE_AFTER_EQUALS,
                        "Espacio después de '=' en una asignación",
                        false,
                        true));
        catalog.add(
                RuleDefinition.flag(SINGLE_SPACE, "Un solo espacio entre cada elemento", false));
        catalog.add(
                RuleDefinition.number(
                        PRINTLN_NEW_LINES,
                        "Líneas en blanco después de cada println (de 0 a 2)",
                        true,
                        DEFAULTS.blankLinesAfterPrintln()));
        if (version == Version.V1_1) {
            catalog.add(
                    RuleDefinition.bool(
                            IF_BRACE_SAME_LINE,
                            "La llave de un if en la misma línea que la condición",
                            true,
                            DEFAULTS.ifBraceSameLine()));
            catalog.add(
                    RuleDefinition.number(
                            IF_INDENT_SIZE,
                            "Espacios de indentación dentro de un if",
                            true,
                            DEFAULTS.indentSizeInsideIf()));
        }
        return List.copyOf(catalog);
    }

    /** Las reglas de lint activas, por nombre, en el orden del catálogo. */
    static Map<String, LintRule> lintRules(Rules rules, Version version) {
        Map<String, LintRule> active = new LinkedHashMap<>();
        if (rules.isEnabled(IDENTIFIER_FORMAT)) {
            IdentifierCase identifierCase =
                    SNAKE_CASE.equals(rules.enumValue(IDENTIFIER_FORMAT))
                            ? IdentifierCase.SNAKE_CASE
                            : IdentifierCase.CAMEL_CASE;
            active.put(IDENTIFIER_FORMAT, new IdentifierCaseRule(identifierCase));
        }
        if (rules.isEnabled(PRINTLN_ARGUMENT)) {
            active.put(PRINTLN_ARGUMENT, new PrintlnArgumentRule());
        }
        if (version == Version.V1_1 && rules.isEnabled(READ_INPUT_ARGUMENT)) {
            active.put(READ_INPUT_ARGUMENT, new ReadInputArgumentRule());
        }
        return active;
    }

    /**
     * Desactivada, cada regla de formato no se aplica: los espacios quedan como estaban, no se
     * agregan líneas después de println, y las del if (que no pueden "no aplicarse") usan el
     * comportamiento por defecto del formatter.
     */
    static FormattingRules formattingRules(Rules rules, Version version) {
        boolean hasIf = version == Version.V1_1;
        return new FormattingRules(
                optionalBoolean(rules, SPACE_BEFORE_COLON),
                optionalBoolean(rules, SPACE_AFTER_COLON),
                optionalBoolean(rules, SPACE_BEFORE_EQUALS),
                optionalBoolean(rules, SPACE_AFTER_EQUALS),
                rules.isEnabled(SINGLE_SPACE),
                rules.isEnabled(PRINTLN_NEW_LINES) ? printlnNewLines(rules) : 0,
                hasIf && rules.isEnabled(IF_BRACE_SAME_LINE)
                        ? rules.booleanValue(IF_BRACE_SAME_LINE)
                        : DEFAULTS.ifBraceSameLine(),
                hasIf && rules.isEnabled(IF_INDENT_SIZE)
                        ? rules.numberValue(IF_INDENT_SIZE)
                        : DEFAULTS.indentSizeInsideIf());
    }

    // Igual que la librería, como máximo 2; y nunca negativo.
    private static int printlnNewLines(Rules rules) {
        return Math.clamp(rules.numberValue(PRINTLN_NEW_LINES), 0, MAX_PRINTLN_NEW_LINES);
    }

    private static Optional<Boolean> optionalBoolean(Rules rules, String name) {
        return rules.isEnabled(name) ? Optional.of(rules.booleanValue(name)) : Optional.empty();
    }
}
