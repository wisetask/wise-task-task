package ru.leti.wise.task.task.logic;

import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.task.TaskGrpc.GetTaskResponse;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.TaskMapper;
import ru.leti.wise.task.task.model.task.TaskGraph;
import ru.leti.wise.task.task.model.task.TaskImplementation;
import ru.leti.wise.task.task.repository.TaskRepository;
import ru.leti.wise.task.task.service.grpc.graph.GraphGrpcService;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class GetTaskOperation {

    private final TaskMapper taskMapper;
    private final TaskRepository taskRepository;
    private final GraphGrpcService graphGrpcService;

    public GetTaskResponse activate(UUID id) {
        var task = taskRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        Status.NOT_FOUND,
                        "Задача с id '%s' не найдена".formatted(id)
                ));
        var taskGrpc = switch (task) {
            case TaskGraph taskGraph -> {
                var graphId = taskGraph.getGraphId();
                var graph = graphId == null ? null : graphGrpcService.getGraphByIdIfPresent(graphId.toString());
                yield taskMapper.toTaskGraph(taskGraph, graph);
            }
            case TaskImplementation taskImplementation -> taskMapper.toTaskImplementation(taskImplementation);
            default -> throw new BusinessException(Status.INTERNAL, "Неожиданный тип задачи");
        };
        return GetTaskResponse.newBuilder()
                .setTask(taskGrpc)
                .build();
    }
}
