package ru.leti.wise.task.task.mapper;

import com.google.protobuf.Timestamp;
import org.mapstruct.CollectionMappingStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.model.Catalog;

import java.time.Instant;
import java.util.List;

@Mapper(componentModel = "spring",
        collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED)
public interface CatalogMapper {

    @Mapping(target = "tasksList", source = "tasks") // JPA -> proto
    TaskOuterClass.Catalog toCatalog(Catalog catalog);

    List<TaskOuterClass.Catalog> toCatalogs(List<Catalog> catalogs);

    @Mapping(target = "tasks", ignore = true)
    Catalog toCatalog(TaskOuterClass.Catalog catalog);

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
