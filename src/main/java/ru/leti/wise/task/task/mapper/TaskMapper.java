package ru.leti.wise.task.task.mapper;

import com.google.protobuf.Timestamp;
import io.grpc.Status;
import org.mapstruct.*;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.model.task.*;

import java.time.Instant;
import java.util.List;

@Mapper(componentModel = "spring",
        collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED)
public interface TaskMapper {

    @Mapping(target = "graphId", source = "task.taskGraph.graph.id")
    @Mapping(target = "condition", source = "task.taskGraph.conditionList")
    @Mapping(target = ".", source = "task.taskGraph")
    TaskGraph toTaskGraph(TaskOuterClass.Task task);

    @ValueMapping(source = "UNRECOGNIZED", target = MappingConstants.NULL)
    GraphType mapGraphType(PluginOuterClass.GraphType graphType);

    @ValueMapping(source = "UNRECOGNIZED", target = MappingConstants.NULL)
    TaskType mapTaskType(TaskOuterClass.TaskType taskType);

    @Mapping(target = ".", source = "task.taskImplementation")
    TaskImplementation toTaskImplementation(TaskOuterClass.Task task);

    @Mapping(target = "id", source = "task.id")
    @Mapping(target = "name", source = "task.name")
    @Mapping(target = "description", source = "task.description")
    @Mapping(target = "category", source = "task.category")
    @Mapping(target = "taskType", source = "task.taskType")
    @Mapping(target = "authorId", source = "task.authorId")
    @Mapping(target = "isPublic", source = "task.isPublic")
    @Mapping(target = "createdAt", source = "task.createdAt")
    @Mapping(target = "updatedAt", source = "task.updatedAt")
    @Mapping(target = "catalogId", source = "task.catalog.id")
    @Mapping(target = "catalog", ignore = true)
    @Mapping(target = "taskImplementation", ignore = true)
    @Mapping(target = "taskGraph.graph", ignore = true)
    @Mapping(target = "taskGraph.isHiddenMistake", source = "task.isHiddenMistake")
    @Mapping(target = "taskGraph.conditionList", source = "task.condition")
    @Mapping(target = "taskGraph.rule", source = "task.rule")
    @Mapping(target = "taskGraph.graphType", source = "task.graphType")
    @Mapping(target = "unknownFields", ignore = true)
    @Mapping(target = "idBytes", ignore = true)
    @Mapping(target = "nameBytes", ignore = true)
    @Mapping(target = "authorIdBytes", ignore = true)
    @Mapping(target = "allFields", ignore = true)
    TaskOuterClass.Task toTaskGraph(TaskGraph task, GraphOuterClass.Graph graph);

    default TaskOuterClass.Task toTask(Task task) {
        if (task instanceof TaskGraph graphTask) {
            // если граф недоступен здесь — можно передать null (граф подтянешь в GetCatalogOperation)
            return toTaskGraph(graphTask, null);
        }
        if (task instanceof TaskImplementation implTask) {
            return toTaskImplementation(implTask);
        }
        throw new BusinessException(Status.INTERNAL , "Unknown task type: " + task.getClass());
    }


    @AfterMapping
    default void setGraph(
            TaskGraph task,
            GraphOuterClass.Graph graph,
            @MappingTarget TaskOuterClass.Task.Builder builder
    ) {
        if (graph != null) {
            builder.getTaskGraphBuilder().setGraph(graph);
        }
    }

    @Mapping(target = "catalogId", source = "task.catalog.id")
    @Mapping(target = "taskGraph", ignore = true)
    @Mapping(target = "taskImplementation", source = ".")
    TaskOuterClass.Task toTaskImplementation(TaskImplementation task);

    default TaskOuterClass.TaskType toTaskType(TaskType taskType) {
        return TaskOuterClass.TaskType.valueOf(taskType.name());
    }

    @ValueMapping(source = "UNRECOGNIZED", target = MappingConstants.NULL)
    PluginType toPluginType(TaskOuterClass.PluginType pluginType);

    default Timestamp map(Instant instant) {
        if (instant == null) {
            return null;
        }
        return Timestamp.newBuilder()
                .setSeconds(instant.getEpochSecond())
                .setNanos(instant.getNano())
                .build();
    }

    default Instant map(Timestamp timestamp) {
        if (timestamp == null) {
            return null;
        }
        return Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos());
    }
}
