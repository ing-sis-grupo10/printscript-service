package ar.edu.austral.grupo10.printscript.service;

import ar.edu.austral.grupo10.printscript.dto.ExecutionResult;
import ar.edu.austral.grupo10.printscript.dto.Problem;
import ar.edu.austral.grupo10.printscript.dto.Rule;
import ar.edu.austral.grupo10.printscript.dto.TestResult;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import org.springframework.stereotype.Service;
import printscript.analyzer.PrintScriptAnalyzer;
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

@Service
public class PrintScriptService {

    private final RulesMapper rulesMapper;

    public PrintScriptService(RulesMapper rulesMapper) {
        this.rulesMapper = rulesMapper;
    }

    // Válido = lexer, parser e intérprete sin errores.
    public List<Problem> validate(String content, String version) {
        Iterator<Result<Statement>> statements =
                interpreter(content, version, silentOutput(), prompt -> prompt);
        List<Problem> errors = new ArrayList<>();
        while (statements.hasNext()) {
            if (statements.next() instanceof Failure<Statement> failure) {
                failure.diagnostics().stream()
                        .filter(d -> d.severity() == Severity.ERROR)
                        .map(this::toProblem)
                        .forEach(errors::add);
            }
        }
        return errors;
    }

    // El linteo solo parsea: no ejecuta.
    public List<Problem> lint(String content, String version, List<Rule> rules) {
        var analyzer =
                new PrintScriptAnalyzer(
                        parser(content, version), rulesMapper.toAnalyzerRules(rules));
        List<Problem> violations = new ArrayList<>();
        while (analyzer.hasNext()) {
            analyzer.next().stream().map(this::toProblem).forEach(violations::add);
        }
        return violations;
    }

    public String format(String content, String version, List<Rule> rules) {
        Version parsed = Version.from(version);
        StringWriter out = new StringWriter();
        FormatterFactory.create(rulesMapper.toFormattingRules(rules), parsed)
                .format(parser(content, version), out);
        return out.toString();
    }

    public ExecutionResult execute(String content, String version, List<String> inputs) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        Deque<String> pending = new ArrayDeque<>(inputs);
        InputSource input =
                prompt -> {
                    if (pending.isEmpty()) {
                        throw new IllegalStateException("Faltan inputs para: " + prompt);
                    }
                    return pending.poll();
                };
        String error = null;
        try {
            Iterator<Result<Statement>> statements = interpreter(content, version, out, input);
            while (statements.hasNext() && error == null) {
                if (statements.next() instanceof Failure<Statement> failure) {
                    error = failure.diagnostics().get(0).message();
                }
            }
        } catch (IllegalStateException e) {
            error = e.getMessage();
        }
        return new ExecutionResult(lines(buffer.toString(StandardCharsets.UTF_8)), error);
    }

    public TestResult test(
            String content, String version, List<String> inputs, List<String> expectedOutputs) {
        ExecutionResult result = execute(content, version, inputs);
        boolean passed = result.error() == null && result.outputs().equals(expectedOutputs);
        return new TestResult(passed, result.outputs(), result.error());
    }

    private Iterator<Result<Statement>> parser(String content, String version) {
        Version parsed = Version.from(version);
        return ParserFactory.create(LexerFactory.create(new StringReader(content), parsed), parsed);
    }

    private Iterator<Result<Statement>> interpreter(
            String content, String version, PrintStream out, InputSource input) {
        return InterpreterFactory.create(
                parser(content, version), Version.from(version), out, input);
    }

    private PrintStream silentOutput() {
        return new PrintStream(OutputStream.nullOutputStream(), false, StandardCharsets.UTF_8);
    }

    private List<String> lines(String output) {
        return output.isEmpty() ? List.of() : List.of(output.split("\\R"));
    }

    // PrintScript cuenta desde 0; al usuario se le muestra desde 1.
    private Problem toProblem(Diagnostic d) {
        return new Problem(d.message(), d.span().start().line() + 1, d.span().start().column() + 1);
    }
}
