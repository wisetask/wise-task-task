package ru.leti.wise.task.task.mapper;

import com.google.protobuf.Timestamp;
import org.mapstruct.*;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.graph.model.Color;
import ru.leti.wise.task.graph.model.Edge;
import ru.leti.wise.task.graph.model.Graph;
import ru.leti.wise.task.graph.model.Vertex;

import java.time.Instant;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring",
        collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED)
public interface GraphMapper {

    @Mapping(target = "vertexList", ignore = true)
    @Mapping(target = "edgeList", ignore = true)
    Graph toGraph(GraphOuterClass.Graph graph);

    @Mapping(target = "xCoordinate", source = "XCoordinate")
    @Mapping(target = "yCoordinate", source = "YCoordinate")
    Vertex toVertex(GraphOuterClass.Vertex vertex);

    Edge toEdge(GraphOuterClass.Edge edge);

    @ValueMapping(source = "UNRECOGNIZED", target = MappingConstants.NULL)
    Color toColor(GraphOuterClass.Color color);

    @Mapping(target = "authorId", source = "authorId")
    @Mapping(target = "isDirect", source = "graph.direct")
    @Mapping(target = "vertexListList", source = "graph.vertexList")
    @Mapping(target = "edgeListList", source = "graph.edgeList")
    GraphOuterClass.Graph toGraph(Graph graph, String id, String authorId, Instant createdAt);

    @Mapping(target = "vertexListList", source = "vertexList")
    @Mapping(target = "edgeListList", source = "edgeList")
    GraphOuterClass.Graph toGraph(Graph graph);

    GraphOuterClass.Vertex toVertex(Vertex vertex);

    GraphOuterClass.Edge toEdge(Edge edge);

    GraphOuterClass.Color toColor(Color color);

    @AfterMapping
    default void mapVertexAndEdgeLists(@MappingTarget Graph.GraphBuilder builder, GraphOuterClass.Graph source) {
        builder.vertexList(source.getVertexListList().stream()
                .map(this::toVertex)
                .collect(Collectors.toList()));
        builder.edgeList(source.getEdgeListList().stream()
                .map(this::toEdge)
                .collect(Collectors.toList()));
    }

    default Timestamp map(Instant instant) {
        if (instant == null) return null;
        return Timestamp.newBuilder()
                .setSeconds(instant.getEpochSecond())
                .setNanos(instant.getNano())
                .build();
    }
}
