package ar.edu.austral.grupo10.printscript.engine;

import ar.edu.austral.grupo10.language.engine.ExecutionResult;
import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import ar.edu.austral.grupo10.language.engine.Problem;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
import printscript.interpreter.runtime.InputSource;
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

    // Se corta en el primer error. Si faltan inputs, también es un error de ejecución.
    @Override
    public ExecutionResult execute(String content, String version, List<String> inputs) {
        Version parsed = Version.from(version);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        Deque<String> pending = new ArrayDeque<>(inputs);
        InputSource input =
                prompt -> {
                    if (pending.isEmpty()) {
                        throw new MissingInputException(prompt);
                    }
                    return pending.poll();
                };
        String error = null;
        try {
            Iterator<Result<Statement>> statements =
                    InterpreterFactory.create(parse(content, parsed), parsed, out, input);
            while (statements.hasNext() && error == null) {
                if (statements.next() instanceof Failure<Statement> failure) {
                    error = failure.diagnostics().get(0).message();
                }
            }
        } catch (MissingInputException e) {
            error = e.getMessage();
        }
        return new ExecutionResult(lines(buffer.toString(StandardCharsets.UTF_8)), error);
    }

    private static Iterator<Result<Statement>> parse(String content, Version version) {
        return ParserFactory.create(
                LexerFactory.create(new StringReader(content), version), version);
    }

    private static List<String> lines(String output) {
        return output.isEmpty() ? List.of() : List.of(output.split("\\R"));
    }

    // PrintScript cuenta líneas y columnas desde 0; el contrato, desde 1.
    private static Problem toProblem(String rule, Diagnostic diagnostic) {
        return new Problem(
                rule,
                diagnostic.message(),
                diagnostic.span().start().line() + 1,
                diagnostic.span().start().column() + 1);
    }

    /** El programa pidió un input y no quedaba ninguno. */
    private static final class MissingInputException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        MissingInputException(String prompt) {
            super("Faltan inputs para: " + prompt);
        }
    }
}
