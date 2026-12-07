package ar.edu.austral.grupo10.printscript.dto;

import java.util.List;

public record CodeRequest(
        String content,
        String version,
        List<Rule> rules,
        List<String> inputs,
        List<String> expectedOutputs) {

    public CodeRequest {
        rules = rules == null ? List.of() : List.copyOf(rules);
        inputs = inputs == null ? List.of() : List.copyOf(inputs);
        expectedOutputs = expectedOutputs == null ? List.of() : List.copyOf(expectedOutputs);
    }
}
