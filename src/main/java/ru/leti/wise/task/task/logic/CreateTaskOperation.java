package ru.leti.wise.task.task.logic;

import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.task.TaskGrpc.CreateTaskRequest;
import ru.leti.wise.task.task.TaskGrpc.CreateTaskResponse;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.TaskMapper;
import ru.leti.wise.task.task.model.task.TaskType;
import ru.leti.wise.task.task.repository.TaskRepository;
import ru.leti.wise.task.task.service.grpc.graph.GraphGrpcService;
import ru.leti.wise.task.task.service.grpc.plugin.PluginGrpcService;
import ru.leti.wise.task.task.validation.TaskValidator;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class CreateTaskOperation {

    private final TaskMapper taskMapper;
    private final TaskRepository taskRepository;
    private final GraphGrpcService graphGrpcService;
    private final PluginGrpcService pluginGrpcService;
    private final TaskValidator taskValidator;

    @Transactional
    public CreateTaskResponse activate(CreateTaskRequest request) {
        var task = request.getTask();
        log.info("User with id: '{}' creating task: '{}'", task.getAuthorId(), task.getName());

        taskValidator.checkFieldTask(task.getName());
        taskValidator.checkFieldTask(task.getDescription());

        if (task.hasTaskGraph()) {
            return createTaskGraph(task);
        } else if (task.hasTaskImplementation()) {
            return createTaskImplementation(task);
        }
        throw new BusinessException(Status.INVALID_ARGUMENT, "Неизвестный тип задачи. Доступные типы задач: " +
                TaskType.getStringTypes()
        );
    }

    private CreateTaskResponse createTaskGraph(TaskOuterClass.Task task) {
        var taskGraph = task.getTaskGraph();


        if (taskGraph.getConditionList().isEmpty()) {
            throw new BusinessException(Status.INVALID_ARGUMENT, "У задачи не установлены условия");
        }
//        checkPlugins(pluginIds, taskGraph.getGraphType()); // TODO: Подумать
        var taskEntity = taskMapper.toTaskGraph(task);
        if (taskGraph.hasGraph()) {
            var savedGraph = graphGrpcService.createGraph(taskGraph.getGraph()).getGraph();
            taskEntity.setGraphId(java.util.UUID.fromString(savedGraph.getId()));
            task = task.toBuilder().setTaskGraph(taskGraph.toBuilder().setGraph(savedGraph)).build();
        }
        taskRepository.save(taskEntity);
        return CreateTaskResponse.newBuilder()
                .setTask(task).build();
    }

    private CreateTaskResponse createTaskImplementation(TaskOuterClass.Task task) {
        var taskImplement = task.getTaskImplementation(); // TODO: добавление графов для задачи
        checkPlugins(List.of(taskImplement.getPluginId()), null);
        var taskEntity = taskMapper.toTaskImplementation(task);
        taskRepository.save(taskEntity);
        return CreateTaskResponse.newBuilder()
                .setTask(task).build();
    }

    public void checkPlugins(List<String> pluginIds, PluginOuterClass.GraphType graphType) {
        var pluginsMap = pluginGrpcService.getPluginsByIds(pluginIds)
                .stream().collect(Collectors.toMap(
                        PluginOuterClass.Plugin::getId,
                        Function.identity()
                ));

        pluginIds.forEach(pluginId -> {
                    if (!pluginsMap.containsKey(pluginId)) {
                        log.warn("Error while creating task. There is no plugin with id: '{}'", pluginId);
                        throw new BusinessException(Status.INVALID_ARGUMENT, "Плагин с id: %s не найден".formatted(pluginId));
                    }
                    var plugin = pluginsMap.get(pluginId);
                    if (graphType != null && !plugin.getGraphType().equals(graphType)) {
                        log.warn("Error while creating taskGraph. GraphType is incorrect in plugin '{}'", pluginId);
                        throw new BusinessException(Status.INVALID_ARGUMENT,
                                "Плагин c id: %s имеет не корректный тип графа".formatted(pluginId));
                    }
                }
        );
    }
}
