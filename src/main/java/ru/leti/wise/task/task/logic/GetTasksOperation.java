package ru.leti.wise.task.task.logic;

import io.grpc.Status;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.pagination.Pagination;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskGrpc.GetAllTaskResponse;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.mapper.TaskMapper;
import ru.leti.wise.task.task.model.task.Task;
import ru.leti.wise.task.task.model.task.TaskGraph;
import ru.leti.wise.task.task.model.task.TaskImplementation;
import ru.leti.wise.task.task.model.task.TaskType;
import ru.leti.wise.task.task.repository.TaskRepository;
import ru.leti.wise.task.task.service.grpc.graph.GraphGrpcService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class GetTasksOperation {

    private final TaskMapper taskMapper;
    private final TaskRepository taskRepository;
    private final GraphGrpcService graphGrpcService;

    public GetAllTaskResponse activate(TaskGrpc.GetAllTaskRequest request) {
        var pagination = request.getPagination();
        var filter = request.getFilter();
        var pageable = PageRequest.of(pagination.getPage(), pagination.getPageSize());
        var specification = byFilter(
                filter
        );
        var taskPage = taskRepository.findAll(
                specification,
                pageable
        );
        var tasks = taskPage.getContent();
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
        var paginationResponse = Pagination.PaginationResponse.newBuilder()
                .setPage(taskPage.getNumber())
                .setPageSize(taskPage.getSize())
                .setTotalCount(taskPage.getTotalElements())
                .setTotalPages(taskPage.getTotalPages())
                .setHasNext(taskPage.hasNext())
                .setHasPrevious(taskPage.hasPrevious())
                .build();
        return GetAllTaskResponse.newBuilder()
                .addAllItems(grpcTasks)
                .setPagination(paginationResponse)
                .build();
    }

    public Specification<Task> byFilter(TaskGrpc.TaskFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.hasName())
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + filter.getName().toLowerCase() + "%"));
            if (filter.hasDescription())
                predicates.add(cb.like(cb.lower(root.get("description")), "%" + filter.getDescription().toLowerCase() + "%"));
            if (filter.hasCategory())
                predicates.add(cb.like(cb.lower(root.get("category")), "%" + filter.getCategory().toLowerCase() + "%"));

            if (filter.hasTaskType())
                predicates.add(cb.equal(
                        root.get("taskType"),
                        TaskType.valueOf(filter.getTaskType().name())
                ));

            if (filter.hasAuthorId())
                predicates.add(cb.equal(root.get("authorId"), UUID.fromString(filter.getAuthorId())));

            if (filter.hasIsPublic())
                predicates.add(cb.equal(
                        root.get("isPublic"),
                        filter.getIsPublic()
                ));
            query.orderBy(cb.desc(root.get("createdAt")));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
