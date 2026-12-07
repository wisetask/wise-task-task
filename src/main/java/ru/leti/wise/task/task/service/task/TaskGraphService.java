package ru.leti.wise.task.task.service.task;

import com.google.protobuf.ByteString;
import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.GraphMapper;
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
    private final GraphMapper graphMapper;
    private final GraphGrpcService graphGrpcService;
    private final SolutionRepository solutionRepository;
    private final PluginGrpcService pluginGrpcService;

    public TaskGrpc.SolveTaskResponse process(TaskOuterClass.Solution solution) {
        SolutionGraph solutionEntity = solutionMapper.toSolutionGraph(solution);
        TaskGraph task = (TaskGraph) taskRepository.findById(solutionEntity.getTaskId())
                .orElseThrow(() -> new BusinessException(
                        Status.NOT_FOUND,
                        "Задача c id '%s' не существует".formatted(solution.getTaskId())));
        if (task.getCondition() == null || task.getCondition().isEmpty()) {
            throw new BusinessException(Status.FAILED_PRECONDITION,
                    "У задачи с id '%s' не установлены условия".formatted(task.getId()));
        }
        var graphs = solution.getSolutionGraph().getGraphsList();
        var authorId = solution.getAuthorId();
        var graphsSaved = graphs.stream().map(graph -> {
            var authoredGraph = graph.toBuilder().setAuthorId(authorId).build();
            return graphGrpcService.createGraph(authoredGraph).getGraph();
        }).toList();
        var pluginResults = task.getCondition().stream()
                .map(pluginInfo -> getPluginResult(pluginInfo, graphsSaved))
                .toList();
        boolean isCorrect = pluginResults.stream()
                .allMatch(SolutionGraph.PluginResult::getIsCorrect);
        solutionEntity.setGraphId(null);
        solutionEntity.setGraphs(graphsSaved.stream().map(graphMapper::toGraph).toList());
        solutionEntity.setResult(pluginResults);
        solutionEntity.setIsCorrect(isCorrect);
        var saved = solutionRepository.saveAndFlush(solutionEntity);
        var solutionResponse = solutionMapper.toSolutionGraph(saved);
        return TaskGrpc.SolveTaskResponse.newBuilder()
                .setSolution(solutionResponse).build();
    }


    private SolutionGraph.PluginResult getPluginResult(
            TaskGraph.PluginInfo pluginInfo,
            List<GraphOuterClass.Graph> graphs
    ) {
        var response = pluginGrpcService.checkPluginSolution(
                String.valueOf(pluginInfo.getPluginId()),
                graphs
        );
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
