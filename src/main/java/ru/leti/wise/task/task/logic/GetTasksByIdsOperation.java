package ru.leti.wise.task.task.logic;

import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.task.TaskGrpc.GetTasksByIdsResponse;
import ru.leti.wise.task.task.TaskGrpc.TaskIds;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.TaskMapper;
import ru.leti.wise.task.task.model.task.Task;
import ru.leti.wise.task.task.model.task.TaskGraph;
import ru.leti.wise.task.task.model.task.TaskImplementation;
import ru.leti.wise.task.task.repository.TaskRepository;
import ru.leti.wise.task.task.service.grpc.graph.GraphGrpcService;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class GetTasksByIdsOperation {

    private final TaskMapper taskMapper;
    private final TaskRepository taskRepository;
    private final GraphGrpcService graphGrpcService;

    public GetTasksByIdsResponse activate(TaskIds request) {
        var ids = request.getTaskIdsList()
                .stream()
                .filter(id -> !id.isBlank())
                .map(UUID::fromString)
                .toList();
        var tasks = ids.isEmpty() ? List.<Task>of() : taskRepository.findAllById(ids);
        var grpcTasks = tasks.stream()
                .map(task -> switch (task) {
                    case TaskGraph taskGraph -> {
                        var graphId = taskGraph.getGraphId();
                        var graph = graphId == null ? null : graphGrpcService.getGraphByIdIfPresent(graphId.toString());
                        yield taskMapper.toTaskGraph(taskGraph, graph);
                    }
                    case TaskImplementation taskImplementation -> taskMapper.toTaskImplementation(taskImplementation);
                    default -> throw new BusinessException(Status.INTERNAL, "Неожиданный тип задачи");
                })
                .toList();
        return GetTasksByIdsResponse.newBuilder()
                .addAllTasks(grpcTasks)
                .build();
    }
}
