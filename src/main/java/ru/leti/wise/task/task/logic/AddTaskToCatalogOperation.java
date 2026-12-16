package ru.leti.wise.task.task.logic;

import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.CatalogMapper;
import ru.leti.wise.task.task.model.Catalog;
import ru.leti.wise.task.task.model.task.Task;
import ru.leti.wise.task.task.repository.CatalogRepository;
import ru.leti.wise.task.task.repository.TaskRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static java.util.stream.Collectors.toSet;

@Component
@Transactional
@RequiredArgsConstructor
public class AddTaskToCatalogOperation {
    private final CatalogMapper catalogMapper;
    private final CatalogRepository catalogRepository;
    private final TaskRepository taskRepository;

    public TaskGrpc.AddTaskToCatalogResponse activate(TaskGrpc.AddTaskToCatalogRequest request){
        UUID catalogId = parseUuid(request.getCatalogId());

        Catalog catalog = catalogRepository.findById(catalogId)
                .orElseThrow(() -> new BusinessException(Status.NOT_FOUND, "Каталог не найден"));

        List<UUID> taskIds = request.getTaskIdsList().stream().map(UUID::fromString).distinct().toList();

        List<Task> tasks = taskRepository.findAllById(taskIds);
        if (tasks.size() != taskIds.size()) {
            throw new BusinessException(Status.NOT_FOUND, "Часть задач не найдена");
        }

        Set<UUID> existingIds = catalog.getTasks().stream().map(Task::getId).collect(toSet());
        List<Task> toAdd = tasks.stream().filter(t -> !existingIds.contains(t.getId())).toList();

        toAdd.forEach(t -> t.setCatalog(catalog));
        taskRepository.saveAll(toAdd);
        catalog.getTasks().addAll(toAdd);

        return TaskGrpc.AddTaskToCatalogResponse.newBuilder()
                .setCatalog(catalogMapper.toCatalog(catalog))
                .build();
    }

    private UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(Status.INVALID_ARGUMENT, "Некорректный UUID: " + value);
        }
    }
}
