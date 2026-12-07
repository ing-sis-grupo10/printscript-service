package ar.edu.austral.grupo10.printscript.service;

import ar.edu.austral.grupo10.printscript.dto.Rule;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import printscript.analyzer.AnalyzerRules;
import printscript.formatter.FormattingRules;

// Traduce la lista de reglas que llega por HTTP a la configuración de PrintScript.
// Los nombres son las mismas claves que usa el archivo de configuración de PrintScript.
@Component
public class RulesMapper {

    public List<Rule> lintCatalog() {
        return List.of(
                new Rule("identifier_format", true, "camel case"),
                new Rule("println_identifier_or_literal_only", true, null),
                new Rule("read_input_identifier_or_literal_only", true, null));
    }

    public List<Rule> formatCatalog() {
        return List.of(
                new Rule("declaration_space_before_colon", false, "false"),
                new Rule("declaration_space_after_colon", false, "true"),
                new Rule("assignment_space_before_equals", false, "true"),
                new Rule("assignment_space_after_equals", false, "true"),
                new Rule("single_space_separation", false, null),
                new Rule("println_new_lines_after_call", true, "1"),
                new Rule("if_brace_same_line", true, null),
                new Rule("if_indent_size", true, "2"));
    }

    public AnalyzerRules toAnalyzerRules(List<Rule> rules) {
        Map<String, Rule> byName = byName(rules.isEmpty() ? lintCatalog() : rules);
        Rule identifier = byName.get("identifier_format");
        AnalyzerRules.IdentifierCase identifierCase =
                identifier != null && "snake case".equalsIgnoreCase(identifier.value())
                        ? AnalyzerRules.IdentifierCase.SNAKE_CASE
                        : AnalyzerRules.IdentifierCase.CAMEL_CASE;
        return new AnalyzerRules(
                identifierCase,
                isEnabled(byName, "identifier_format"),
                isEnabled(byName, "println_identifier_or_literal_only"),
                isEnabled(byName, "read_input_identifier_or_literal_only"));
    }

    public FormattingRules toFormattingRules(List<Rule> rules) {
        Map<String, Rule> byName = byName(rules.isEmpty() ? formatCatalog() : rules);
        return new FormattingRules(
                optionalBoolean(byName, "declaration_space_before_colon"),
                optionalBoolean(byName, "declaration_space_after_colon"),
                optionalBoolean(byName, "assignment_space_before_equals"),
                optionalBoolean(byName, "assignment_space_after_equals"),
                isEnabled(byName, "single_space_separation"),
                integer(byName, "println_new_lines_after_call", 0),
                isEnabled(byName, "if_brace_same_line"),
                integer(byName, "if_indent_size", 2));
    }

    private Map<String, Rule> byName(List<Rule> rules) {
        return rules.stream().collect(Collectors.toMap(Rule::name, Function.identity()));
    }

    private boolean isEnabled(Map<String, Rule> rules, String name) {
        Rule rule = rules.get(name);
        return rule != null && rule.enabled();
    }

    // Deshabilitada = PrintScript no toca ese espacio (Optional.empty).
    private Optional<Boolean> optionalBoolean(Map<String, Rule> rules, String name) {
        return isEnabled(rules, name)
                ? Optional.of(Boolean.parseBoolean(rules.get(name).value()))
                : Optional.empty();
    }

    private int integer(Map<String, Rule> rules, String name, int disabledValue) {
        return isEnabled(rules, name) ? Integer.parseInt(rules.get(name).value()) : disabledValue;
    }
}
