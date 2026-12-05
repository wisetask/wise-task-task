package ru.leti.wise.task.task.model.dto;

import ru.leti.wise.task.task.model.solution.SolutionImplementation;

import java.util.List;

public record PluginImplementationResult(
        Boolean isCorrect,
        List<SolutionImplementation.GraphResult> results
) {
}
