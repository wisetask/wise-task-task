package ru.leti.wise.task.task.service.grpc.plugin;

import com.google.protobuf.ByteString;
import io.grpc.Grpc;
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

    public String checkPluginSolution(
            String pluginId,
            List<GraphOuterClass.Graph> graphs
    ) {
        var request = PluginGrpc.ExecutePluginOnGraphsRequest.newBuilder()
                .addAllGraphs(graphs)
                .setPluginId(pluginId)
                .build();
        return pluginService.executePluginOnGraphs(request).getResultsList().getFirst();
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
