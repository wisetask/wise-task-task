package ru.leti.wise.task.task.service.grpc.plugin;

import com.google.protobuf.ByteString;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.PluginGrpc;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.plugin.PluginServiceGrpc;
import ru.leti.wise.task.task.TaskOuterClass;

import java.util.List;


@Component
@RequiredArgsConstructor
public class PluginGrpcService {

    private final PluginServiceGrpc.PluginServiceBlockingStub pluginService;

    public String checkPluginSolution(String pluginId, GraphOuterClass.Graph graph) {
        var request = PluginGrpc.ExecutePluginOnGraphsRequest.newBuilder()
                .addAllGraphs(List.of(graph))
                .setPluginId(pluginId)
                .build();
        return pluginService.executePluginOnGraph(request).getResultsList().getFirst();
    }

    public PluginOuterClass.ImplementationResult checkPluginImplementation(String pluginId, ByteString file) {
        var request = PluginGrpc.CheckPluginImplementationRequest.newBuilder()
                .setId(pluginId)
                .setFile(file)
                .build();
        return pluginService.checkPluginImplementation(request).getImplementationResult();
    }

    public List<PluginOuterClass.Plugin> getPluginsByIds(List<String> pluginsIds) {
        var request = PluginGrpc.PluginIds.newBuilder().addAllPluginIds(pluginsIds).build();
        return pluginService.getPluginsByIds(request).getPluginsList();
    }
}
