package ru.leti.wise.task.task.mapper;

import com.google.protobuf.ByteString;
import com.google.protobuf.Timestamp;
import io.grpc.Status;
import org.mapstruct.CollectionMappingStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.error.BusinessException;
import ru.leti.wise.task.task.model.solution.Solution;
import ru.leti.wise.task.task.model.solution.SolutionGraph;
import ru.leti.wise.task.task.model.solution.SolutionImplementation;
import ru.leti.wise.task.task.model.task.TaskType;

import java.time.Instant;
import java.util.List;

@Mapper(componentModel = "spring",
        uses = {GraphMapper.class},
        collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED)
public interface SolutionMapper {

    default Solution toSolution(TaskOuterClass.Solution solution) {
        if (solution.hasSolutionGraph()) {
            return toSolutionGraph(solution);
        } else if (solution.hasSolutionImplementation()) {
            return toSolutionImplementation(solution);
        }
        throw new BusinessException(Status.INVALID_ARGUMENT, "Неизвестный тип решения. Доступные типы решения: " +
                TaskType.getStringTypes());
    }


    @Mapping(target = ".", source = "solution.solutionGraph")
    @Mapping(target = "result", ignore = true)
    @Mapping(target = "graphId", ignore = true)
    @Mapping(target = "graphs", source = "solution.solutionGraph.graphsList")
    SolutionGraph toSolutionGraph(TaskOuterClass.Solution solution);

    @Mapping(target = ".", source = "solution.solutionImplementation")
    @Mapping(target = "implementationResult", ignore = true)
    @Mapping(target = "file", expression = "java(solution.getSolutionImplementation().getFile().toByteArray())")
    SolutionImplementation toSolutionImplementation(TaskOuterClass.Solution solution);

    default TaskOuterClass.Solution toSolution(Solution solution) {
        if (solution instanceof SolutionGraph) {
            return toSolutionGraph((SolutionGraph) solution);
        } else if (solution instanceof SolutionImplementation) {
            return toSolutionImplementation((SolutionImplementation) solution);
        }
        throw new BusinessException(Status.INVALID_ARGUMENT, "Неизвестный тип решения. Доступные типы решения: " +
                TaskType.getStringTypes());
    }

    @Mapping(target = "createdAt", source = "createdAt", qualifiedByName = "solutionInstantToTimestamp")
    @Mapping(target = "solutionGraph.pluginResultsList", source = "result")
    @Mapping(target = "solutionGraph.graphsList", source = "graphs")
    @Mapping(target = "solutionImplementation", ignore = true)
    TaskOuterClass.Solution toSolutionGraph(SolutionGraph solution);

    @Mapping(target = "createdAt", source = "createdAt", qualifiedByName = "solutionInstantToTimestamp")
    @Mapping(target = "solutionImplementation", source = ".")
    @Mapping(target = "solutionImplementation.file", source = "file")
    @Mapping(target = "solutionImplementation.implementationResultList", source = "implementationResult")
    @Mapping(target = "solutionGraph", ignore = true)
    TaskOuterClass.Solution toSolutionImplementation(SolutionImplementation solution);


    List<TaskOuterClass.Solution> toSolutions(List<Solution> solution);

    @Named("solutionInstantToTimestamp")
    default Timestamp map(Instant instant) {
        if (instant == null) return null;
        return Timestamp.newBuilder()
                .setSeconds(instant.getEpochSecond())
                .setNanos(instant.getNano())
                .build();
    }

    default Instant map(Timestamp timestamp) {
        if (timestamp == null) return null;
        return Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos());
    }

    default ByteString map(byte[] bytes) {
        if (bytes == null) return null;
        return ByteString.copyFrom(bytes);
    }

    default byte[] map(ByteString byteString) {
        if (byteString == null) return null;
        return byteString.toByteArray();
    }
}
