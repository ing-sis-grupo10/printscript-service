package ar.edu.austral.grupo10.printscript.dto;

import java.util.List;

public record ExecutionResult(List<String> outputs, String error) {}
