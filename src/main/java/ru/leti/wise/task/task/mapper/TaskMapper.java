package ru.leti.wise.task.task.mapper;

import com.google.protobuf.Timestamp;
import io.grpc.Status;
import org.mapstruct.*;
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
    @Mapping(target = ".", source = "task.taskGraph")
    TaskGraph toTaskGraph(TaskOuterClass.Task task);

    @ValueMapping(source = "UNRECOGNIZED", target = MappingConstants.NULL)
    GraphType mapGraphType(PluginOuterClass.GraphType graphType);

    @ValueMapping(source = "UNRECOGNIZED", target = MappingConstants.NULL)
    TaskType mapTaskType(TaskOuterClass.TaskType taskType);

    @Mapping(target = ".", source = "task.taskImplementation")
    TaskImplementation toTaskImplementation(TaskOuterClass.Task task);

    default TaskOuterClass.Task toTask(Task task) {
        if (task instanceof TaskGraph) {
            return toTaskGraph((TaskGraph) task);
        } else if (task instanceof TaskImplementation) {
            return toTaskImplementation((TaskImplementation) task);
        }
        throw new BusinessException(Status.INVALID_ARGUMENT, "Неизвестный тип задачи. Доступные типы задач: " +
                TaskType.getStringTypes()
        );
    }

    @Mapping(target = "taskImplementation", ignore = true)
    @Mapping(target = "taskGraph.graph.id", source = "graphId")
    @Mapping(target = "taskGraph.isHiddenMistake", source = "isHiddenMistake")
    @Mapping(target = "taskGraph.conditionList", source = "condition")
    @Mapping(target = "taskGraph.rule", source = "rule")
    TaskOuterClass.Task toTaskGraph(TaskGraph task);

    @Mapping(target = "taskGraph", ignore = true)
    @Mapping(target = "taskImplementation", source = ".")
    TaskOuterClass.Task toTaskImplementation(TaskImplementation task);

    default TaskOuterClass.TaskType toTaskType(TaskType taskType) {
        return TaskOuterClass.TaskType.valueOf(taskType.name());
    }

    default TaskOuterClass.PluginType toPluginType(PluginType pluginType) {
        return TaskOuterClass.PluginType.valueOf(pluginType.name());
    }

    List<TaskOuterClass.Task> toTasks(List<Task> tasks);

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
