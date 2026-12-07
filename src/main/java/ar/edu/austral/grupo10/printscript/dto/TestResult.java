package ar.edu.austral.grupo10.printscript.dto;

import java.util.List;

public record TestResult(boolean passed, List<String> outputs, String error) {}
