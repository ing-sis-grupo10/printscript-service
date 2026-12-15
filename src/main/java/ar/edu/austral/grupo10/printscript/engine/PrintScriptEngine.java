package ar.edu.austral.grupo10.printscript.engine;

import ar.edu.austral.grupo10.language.engine.Console;
import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import ar.edu.austral.grupo10.language.engine.Problem;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import printscript.analyzer.PrintScriptAnalyzer;
import printscript.analyzer.rules.LintRule;
import printscript.ast.Statement;
import printscript.common.Version;
import printscript.common.result.Diagnostic;
import printscript.common.result.Failure;
import printscript.common.result.Result;
import printscript.common.result.Severity;
import printscript.formatter.FormatterFactory;
import printscript.interpreter.InterpreterFactory;
import printscript.lexer.LexerFactory;
import printscript.parser.ParserFactory;

/**
 * PrintScript como servicio de lenguaje: traduce cada operación del contrato a las librerías de
 * printscript (lexer, parser, analyzer, formatter e intérprete). language-core ya validó la
 * versión, las reglas y, salvo en {@link #validate}, el código.
 */
public class PrintScriptEngine implements LanguageEngine {

    private final LanguageInfo info;

    /**
     * @param printscriptVersion versión de la librería de printscript; cuando cambia, Snippet
     *     Service re-valida los snippets (#17)
     */
    public PrintScriptEngine(String printscriptVersion) {
        List<String> versions = Arrays.stream(Version.values()).map(Version::label).toList();
        this.info =
                new LanguageInfo(
                        "printscript",
                        versions,
                        Version.latest().label(),
                        printscriptVersion,
                        "ps");
    }

    @Override
    public LanguageInfo info() {
        return info;
    }

    @Override
    public List<RuleDefinition> lintRules(String version) {
        return RulesMapper.lintCatalog(Version.from(version));
    }

    @Override
    public List<RuleDefinition> formatRules(String version) {
        return RulesMapper.formatCatalog(Version.from(version));
    }

    // Válido = sin errores de léxico ni de sintaxis. No ejecuta: un readInput sin inputs es válido.
    @Override
    public List<Problem> validate(String content, String version) {
        Iterator<Result<Statement>> statements = parse(content, Version.from(version));
        List<Problem> errors = new ArrayList<>();
        while (statements.hasNext()) {
            if (statements.next() instanceof Failure<Statement> failure) {
                failure.diagnostics().stream()
                        .filter(diagnostic -> diagnostic.severity() == Severity.ERROR)
                        .map(diagnostic -> toProblem(null, diagnostic))
                        .forEach(errors::add);
            }
        }
        return errors;
    }

    // Se parsea una vez y se corre el analyzer una vez por regla, así cada violación sabe qué
    // regla la generó (la librería no lo informa).
    @Override
    public List<Problem> lint(String content, String version, Rules rules) {
        Version parsed = Version.from(version);
        List<Result<Statement>> statements = new ArrayList<>();
        parse(content, parsed).forEachRemaining(statements::add);

        List<Problem> violations = new ArrayList<>();
        for (Map.Entry<String, LintRule> rule : RulesMapper.lintRules(rules, parsed).entrySet()) {
            var analyzer = new PrintScriptAnalyzer(statements.iterator(), List.of(rule.getValue()));
            while (analyzer.hasNext()) {
                analyzer.next().stream()
                        .map(diagnostic -> toProblem(rule.getKey(), diagnostic))
                        .forEach(violations::add);
            }
        }
        violations.sort(Comparator.comparingInt(Problem::line).thenComparingInt(Problem::column));
        return violations;
    }

    @Override
    public String format(String content, String version, Rules rules) {
        Version parsed = Version.from(version);
        StringWriter out = new StringWriter();
        FormatterFactory.create(RulesMapper.formattingRules(rules, parsed), parsed)
                .format(parse(content, parsed), out);
        return out.toString();
    }

    // Se corta en el primer error. El intérprete avanza de a una sentencia, así que cada salida
    // llega a la consola antes de ejecutar la siguiente.
    @Override
    public Optional<String> run(String content, String version, Console console) {
        Version parsed = Version.from(version);
        LineOutputStream lines = new LineOutputStream(console::print);
        try (PrintStream out = new PrintStream(lines, true, StandardCharsets.UTF_8)) {
            Iterator<Result<Statement>> statements =
                    InterpreterFactory.create(parse(content, parsed), parsed, out, console::read);
            while (statements.hasNext()) {
                if (statements.next() instanceof Failure<Statement> failure) {
                    return Optional.of(failure.diagnostics().get(0).message());
                }
            }
            return Optional.empty();
        }
    }

    private static Iterator<Result<Statement>> parse(String content, Version version) {
        return ParserFactory.create(
                LexerFactory.create(new StringReader(content), version), version);
    }

    // PrintScript cuenta líneas y columnas desde 0; el contrato, desde 1.
    private static Problem toProblem(String rule, Diagnostic diagnostic) {
        return new Problem(
                rule,
                diagnostic.message(),
                diagnostic.span().start().line() + 1,
                diagnostic.span().start().column() + 1);
    }
}
