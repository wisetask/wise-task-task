package ru.leti.wise.task.task.logic;

import io.grpc.Status;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.GraphMapper;
import ru.leti.wise.task.task.mapper.SolutionMapper;
import ru.leti.wise.task.task.model.solution.Solution;
import ru.leti.wise.task.task.model.solution.SolutionGraph;
import ru.leti.wise.task.task.repository.SolutionRepository;
import ru.leti.wise.task.task.service.grpc.graph.GraphGrpcService;

import java.util.List;

import static java.util.UUID.fromString;

@Component
@RequiredArgsConstructor
public class GetTaskSolutionOperation {

    private final SolutionMapper solutionMapper;
    private final SolutionRepository solutionRepository;
    private final GraphMapper graphMapper;
    private final GraphGrpcService graphGrpcService;

    @Transactional
    public TaskGrpc.GetTaskSolutionResponse activate(TaskGrpc.GetTaskSolutionRequest request) {
        var solution = solutionRepository.findById(fromString(request.getId()))
                .orElseThrow(() -> new BusinessException(Status.NOT_FOUND,
                        "Решение с id '%s' не найдено".formatted(request.getId())));
        var solutionGrpc = getSolutionAndEnrichWithGraph(solution);
        return TaskGrpc.GetTaskSolutionResponse.newBuilder()
                .setSolution(solutionGrpc)
                .build();
    }

    public TaskOuterClass.Solution getSolutionAndEnrichWithGraph(Solution solution) {
        if(solution instanceof SolutionGraph solutionGraph) {
            var graphId = solutionGraph.getGraphId();
            if(solutionGraph.getGraphs() == null && graphId != null){
                var graphGrpc = graphGrpcService.getGraphByIdIfPresent(graphId.toString());
                if (graphGrpc == null) {
                    solutionGraph.setGraphs(List.of());
                } else {
                    var graph = graphMapper.toGraph(graphGrpc);
                    solutionGraph.setGraphs(List.of(graph));
                }
                solutionGraph.setGraphId(null);
            }
        }
        solutionRepository.save(solution);
        return solutionMapper.toSolution(solution);
    }
}
