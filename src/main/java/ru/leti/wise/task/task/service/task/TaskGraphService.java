package ru.leti.wise.task.task.service.task;

import com.google.protobuf.ByteString;
import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.SolutionMapper;
import ru.leti.wise.task.task.model.dto.PluginImplementationResult;
import ru.leti.wise.task.task.model.solution.SolutionGraph;
import ru.leti.wise.task.task.model.solution.SolutionImplementation;
import ru.leti.wise.task.task.model.task.*;
import ru.leti.wise.task.task.repository.SolutionRepository;
import ru.leti.wise.task.task.repository.TaskRepository;
import ru.leti.wise.task.task.service.grpc.graph.GraphGrpcService;
import ru.leti.wise.task.task.service.grpc.plugin.PluginGrpcService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TaskGraphService {

    private static final String TRUE_PROPERTY = "Выполняется";
    private static final String FALSE_PROPERTY = "Не выполняется";

    private final TaskRepository taskRepository;
    private final SolutionMapper solutionMapper;
    private final GraphGrpcService graphGrpcService;
    private final SolutionRepository solutionRepository;
    private final PluginGrpcService pluginGrpcService;

    public TaskGrpc.SolveTaskResponse process(TaskOuterClass.Solution solution) {
        SolutionGraph solutionEntity = solutionMapper.toSolutionGraph(solution);
        TaskGraph task = (TaskGraph) taskRepository.findById(solutionEntity.getTaskId())
                .orElseThrow(() -> new BusinessException(
                        Status.NOT_FOUND,
                        "Задача c id '%s' не существует".formatted(solution.getTaskId())));
        var graph = solution.getSolutionGraph().getGraph();
        var authorId = solution.getAuthorId();
        graph.toBuilder().setAuthorId(authorId).build();
        var graphResponse = graphGrpcService.createGraph(graph).getGraph();
        var graphId = UUID.fromString(graphResponse.getId());
        var pluginResults = task.getCondition().stream()
                .map(pluginInfo -> getPluginResult(pluginInfo, graphResponse))
                .toList();
        boolean isCorrect = pluginResults.stream()
                .allMatch(SolutionGraph.PluginResult::getIsCorrect);
        solutionEntity.setGraphId(graphId);
        solutionEntity.setResult(pluginResults);
        solutionEntity.setIsCorrect(isCorrect);
        solutionRepository.save(solutionEntity);
        var solutionResponse = solutionMapper.toSolutionGraph(solutionEntity);
        return TaskGrpc.SolveTaskResponse.newBuilder()
                .setSolution(solutionResponse).build();
    }


    private SolutionGraph.PluginResult getPluginResult(TaskGraph.PluginInfo pluginInfo,
                                                       GraphOuterClass.Graph graph) { // TODO: pluginType - GRAPH_NEW_GRAPH
        var response = pluginGrpcService.checkPluginSolution(String.valueOf(pluginInfo.getPluginId()), graph);
        var isCorrect = isCorrect(pluginInfo, response);
        return SolutionGraph.PluginResult.builder()
                .pluginId(pluginInfo.getPluginId())
                .isCorrect(isCorrect)
                .trueValue(pluginInfo.getValue())
                .value(response)
                .pluginMessage(pluginInfo.getMistakeText())
                .build();
    }

    private boolean isCorrect(TaskGraph.PluginInfo pluginInfo, String response) {
        var isCorrect = false;
        if (pluginInfo.getPluginType() == PluginType.GRAPH_CHARACTERISTIC) {
            isCorrect = validateCharacteristic(
                    Integer.parseInt(response),
                    Integer.parseInt(pluginInfo.getValue()),
                    pluginInfo.getSign());
        } else {
            if (response.equals("true") && TRUE_PROPERTY.equals(pluginInfo.getValue()) ||
                    response.equals("false") && FALSE_PROPERTY.equals(pluginInfo.getValue())) {
                isCorrect = true;
            }
        }
        return isCorrect;
    }

    private Boolean validateCharacteristic(Integer response, Integer value, String sign) {
        return switch (sign) {
            case ">" -> response > value;
            case "<" -> response < value;
            case "=" -> response.equals(value);
            case ">=" -> response >= value;
            case "<=" -> response <= value;
            default -> false;
        };
    }
}
