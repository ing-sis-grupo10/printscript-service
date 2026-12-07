package ar.edu.austral.grupo10.printscript.controller;

import ar.edu.austral.grupo10.printscript.dto.CodeRequest;
import ar.edu.austral.grupo10.printscript.dto.ExecutionResult;
import ar.edu.austral.grupo10.printscript.dto.Problem;
import ar.edu.austral.grupo10.printscript.dto.Rule;
import ar.edu.austral.grupo10.printscript.dto.TestResult;
import ar.edu.austral.grupo10.printscript.service.PrintScriptService;
import ar.edu.austral.grupo10.printscript.service.RulesMapper;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PrintScriptController {

    private final PrintScriptService service;
    private final RulesMapper rulesMapper;

    public PrintScriptController(PrintScriptService service, RulesMapper rulesMapper) {
        this.service = service;
        this.rulesMapper = rulesMapper;
    }

    @PostMapping("/validate")
    public ResponseEntity<Map<String, Object>> validate(@RequestBody CodeRequest request) {
        List<Problem> errors = service.validate(request.content(), request.version());
        if (errors.isEmpty()) {
            return ResponseEntity.ok(Map.of("valid", true));
        }
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(Map.of("errors", errors));
    }

    @PostMapping("/lint")
    public Map<String, List<Problem>> lint(@RequestBody CodeRequest request) {
        return Map.of(
                "violations", service.lint(request.content(), request.version(), request.rules()));
    }

    @PostMapping("/format")
    public ResponseEntity<Map<String, Object>> format(@RequestBody CodeRequest request) {
        List<Problem> errors = service.validate(request.content(), request.version());
        if (!errors.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                    .body(Map.of("errors", errors));
        }
        String formatted = service.format(request.content(), request.version(), request.rules());
        return ResponseEntity.ok(Map.of("content", formatted));
    }

    @PostMapping("/execute")
    public ExecutionResult execute(@RequestBody CodeRequest request) {
        return service.execute(request.content(), request.version(), request.inputs());
    }

    @PostMapping("/test")
    public TestResult test(@RequestBody CodeRequest request) {
        return service.test(
                request.content(), request.version(), request.inputs(), request.expectedOutputs());
    }

    @GetMapping("/rules/lint")
    public List<Rule> lintRules() {
        return rulesMapper.lintCatalog();
    }

    @GetMapping("/rules/format")
    public List<Rule> formatRules() {
        return rulesMapper.formatCatalog();
    }
}
