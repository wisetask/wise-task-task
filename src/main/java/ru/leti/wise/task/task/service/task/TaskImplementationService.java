package ru.leti.wise.task.task.service.task;

import com.google.protobuf.ByteString;
import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.GraphMapper;
import ru.leti.wise.task.task.mapper.SolutionMapper;
import ru.leti.wise.task.task.model.dto.PluginImplementationResult;
import ru.leti.wise.task.task.model.solution.SolutionImplementation;
import ru.leti.wise.task.task.model.task.TaskImplementation;
import ru.leti.wise.task.task.repository.SolutionRepository;
import ru.leti.wise.task.task.repository.TaskRepository;
import ru.leti.wise.task.task.service.grpc.plugin.PluginGrpcService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TaskImplementationService {

    private final TaskRepository taskRepository;
    private final PluginGrpcService pluginGrpcService;
    private final SolutionMapper solutionMapper;
    private final SolutionRepository solutionRepository;
    private final GraphMapper graphMapper;

    public TaskGrpc.SolveTaskResponse process(TaskOuterClass.Solution solution) {
        SolutionImplementation solutionEntity = solutionMapper.toSolutionImplementation(solution);
        TaskImplementation task = (TaskImplementation) taskRepository.findById(solutionEntity.getTaskId()) // TODO: графы
                .orElseThrow(() -> new BusinessException(
                        Status.NOT_FOUND,
                        "Задача с id '%s' не существует".formatted(solution.getTaskId())
                ));
        var file = solution.getSolutionImplementation().getFile();
        var pluginResult = getPluginResult(task.getPluginId(), file);
        solutionEntity.setImplementationResult(pluginResult.results());
        solutionEntity.setIsCorrect(pluginResult.isCorrect());
        var saved = solutionRepository.saveAndFlush(solutionEntity);
        var solutionResponse = solutionMapper.toSolutionImplementation(saved);

        return TaskGrpc.SolveTaskResponse.newBuilder().setSolution(solutionResponse).build();
    }

    private PluginImplementationResult getPluginResult(UUID pluginId, ByteString file) {
        var response = pluginGrpcService.checkPluginImplementation(pluginId.toString(), file);
        var pluginResults = response.getGraphTestResultsList().stream().map(graphTestResult ->
                new SolutionImplementation.GraphResult(
                        graphTestResult.getGraphsList().stream().map(graphMapper::toGraph).toList(),
                        graphTestResult.getOriginalTimeResult(),
                        graphTestResult.getTimeResult(),
                        graphTestResult.getOriginalResult(),
                        graphTestResult.getResult()
                )).toList();
        return new PluginImplementationResult(
                response.getResult(),
                pluginResults
        );
    }
}
