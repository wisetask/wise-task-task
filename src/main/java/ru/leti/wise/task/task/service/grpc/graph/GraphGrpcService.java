package ru.leti.wise.task.task.service.grpc.graph;

import io.micrometer.observation.annotation.Observed;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphGrpc;
import ru.leti.wise.task.graph.GraphGrpc.GenerateGraphRequest;
import ru.leti.wise.task.graph.GraphOuterClass.Graph;
import ru.leti.wise.task.graph.GraphServiceGrpc;

import java.util.UUID;


@Component
@Observed
@RequiredArgsConstructor
@Slf4j
public class GraphGrpcService {

    private final GraphServiceGrpc.GraphServiceBlockingStub graphService;

    public Graph getGraph(int edgeCount, int vertexCount, boolean isDirect) {
        var request = GenerateGraphRequest.newBuilder()
                .setEdgeCount(edgeCount)
                .setVertexCount(vertexCount)
                .setIsDirect(isDirect)
                .build();

        return graphService.generateRandomGraph(request).getGraph();
    }

    public GraphGrpc.CreateGraphResponse createGraph(Graph graph) {
        var request = GraphGrpc.CreateGraphRequest.newBuilder()
                .setGraph(graph)
                .build();
        return graphService.createGraph(request);
    }

    public Graph getGraphById(String graphId) {
        var request = GraphGrpc.GetGraphByIdRequest.newBuilder()
                .setId(graphId)
                .build();

        return graphService.getGraphById(request).getGraph();
    }

    public Graph getGraphByIdIfPresent(String graphId) {
        try {
            return getGraphById(graphId);
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() != Status.Code.NOT_FOUND) {
                throw e;
            }
            log.warn("Graph referenced by another resource was not found: graphId={}", graphId);
            return null;
        }
    }

    public String deleteGraph(String graphID) {
        var request = GraphGrpc.RemoveGraphRequest.newBuilder().setId(graphID).build();
        return graphService.removeGraph(request).getId();
    }
}
