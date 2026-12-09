package ru.leti.wise.task.task.it;

import com.google.protobuf.ByteString;
import com.google.protobuf.Empty;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.grpc.server.exception.GrpcExceptionHandlerInterceptor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.task.TaskGrpc;
import ru.leti.wise.task.task.TaskOuterClass;
import ru.leti.wise.task.task.TaskServiceGrpc;
import ru.leti.wise.task.task.model.solution.SolutionGraph;
import ru.leti.wise.task.task.model.solution.SolutionImplementation;
import ru.leti.wise.task.task.model.task.TaskImplementation;
import ru.leti.wise.task.task.model.task.TaskGraph;
import ru.leti.wise.task.task.repository.SolutionRepository;
import ru.leti.wise.task.task.repository.TaskRepository;
import ru.leti.wise.task.task.service.grpc.graph.GraphGrpcService;
import ru.leti.wise.task.task.service.grpc.TaskGrpcService;
import ru.leti.wise.task.task.service.grpc.plugin.PluginGrpcService;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ru.leti.wise.task.pagination.Pagination;
import ru.leti.wise.task.graph.GraphGrpc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {"spring.grpc.server.port=0", "spring.liquibase.change-log=classpath:/db/database-changelog.xml"})
@Testcontainers
class TaskGrpcIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired TaskGrpcService grpcService;
    @Autowired GrpcExceptionHandlerInterceptor exceptionHandlerInterceptor;
    @Autowired TaskRepository repository;
    @Autowired SolutionRepository solutionRepository;
    @MockitoBean PluginGrpcService pluginGrpcService;
    @MockitoBean GraphGrpcService graphGrpcService;

    private Server server;
    private ManagedChannel channel;
    private TaskServiceGrpc.TaskServiceBlockingStub client;

    @BeforeEach
    void startGrpc() throws Exception {
        server = ServerBuilder.forPort(0)
                .addService(ServerInterceptors.intercept(grpcService, exceptionHandlerInterceptor))
                .build().start();
        channel = ManagedChannelBuilder.forAddress("localhost", server.getPort()).usePlaintext().build();
        client = TaskServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void stopGrpc() throws Exception {
        channel.shutdownNow();
        server.shutdownNow();
        solutionRepository.deleteAll();
        repository.deleteAll();
    }

    @Test
    void createAndReadImplementationTask() {
        String id = UUID.randomUUID().toString();
        String authorId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        when(pluginGrpcService.getPluginsByIds(List.of(pluginId))).thenReturn(List.of(
                PluginOuterClass.Plugin.newBuilder().setId(pluginId).build()));

        var task = TaskOuterClass.Task.newBuilder()
                .setId(id).setName("Shortest path").setDescription("Find a route")
                .setCategory("Algorithms").setTaskType(TaskOuterClass.TaskType.IMPLEMENTATION)
                .setAuthorId(authorId).setIsPublic(true)
                .setTaskImplementation(TaskOuterClass.TaskImplementation.newBuilder().setPluginId(pluginId))
                .build();

        assertEquals(task, client.createTask(TaskGrpc.CreateTaskRequest.newBuilder().setTask(task).build()).getTask());

        var saved = assertInstanceOf(TaskImplementation.class, repository.findById(UUID.fromString(id)).orElseThrow());
        assertEquals(task.getName(), saved.getName());
        assertEquals(task.getDescription(), saved.getDescription());
        assertEquals(task.getCategory(), saved.getCategory());
        assertEquals(UUID.fromString(authorId), saved.getAuthorId());
        assertEquals(UUID.fromString(pluginId), saved.getPluginId());
        assertTrue(saved.getIsPublic());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        var returned = client.getTask(TaskGrpc.GetTaskRequest.newBuilder().setId(id).build()).getTask();
        assertEquals(task.getId(), returned.getId());
        assertEquals(task.getName(), returned.getName());
        assertEquals(task.getDescription(), returned.getDescription());
        assertEquals(task.getCategory(), returned.getCategory());
        assertEquals(task.getTaskType(), returned.getTaskType());
        assertEquals(task.getAuthorId(), returned.getAuthorId());
        assertEquals(task.getIsPublic(), returned.getIsPublic());
        assertEquals(pluginId, returned.getTaskImplementation().getPluginId());
        assertEquals(saved.getCreatedAt(), Instant.ofEpochSecond(returned.getCreatedAt().getSeconds(), returned.getCreatedAt().getNanos()));
        assertEquals(saved.getUpdatedAt(), Instant.ofEpochSecond(returned.getUpdatedAt().getSeconds(), returned.getUpdatedAt().getNanos()));
    }

    @Test
    void createAndReadGraphTask() {
        String id = UUID.randomUUID().toString();
        String graphId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        var graph = GraphOuterClass.Graph.newBuilder().setId(graphId).setName("Input graph").build();
        when(pluginGrpcService.getPluginsByIds(List.of(pluginId))).thenReturn(List.of(
                PluginOuterClass.Plugin.newBuilder().setId(pluginId)
                        .setGraphType(PluginOuterClass.GraphType.DIRECT).build()));
        when(graphGrpcService.getGraphById(graphId)).thenReturn(graph);
        when(graphGrpcService.getGraphByIdIfPresent(graphId)).thenReturn(graph);
        when(graphGrpcService.createGraph(any())).thenReturn(GraphGrpc.CreateGraphResponse.newBuilder()
                .setGraph(graph).build());

        var condition = TaskOuterClass.PluginInfo.newBuilder().setPluginId(pluginId)
                .setValue("true").setMistakeText("Try again").setSign("=")
                .setPluginType(TaskOuterClass.PluginType.GRAPH_PROPERTY).setOrder(2).build();
        var rule = TaskOuterClass.Rule.newBuilder().setIsColor(true).setIsEdit(true).build();
        var task = TaskOuterClass.Task.newBuilder().setId(id).setName("Graph task")
                .setDescription("Check a graph").setCategory("Graphs")
                .setTaskType(TaskOuterClass.TaskType.GRAPH)
                .setAuthorId(UUID.randomUUID().toString()).setIsPublic(false)
                .setTaskGraph(TaskOuterClass.TaskGraph.newBuilder().setGraph(graph)
                        .setGraphType(PluginOuterClass.GraphType.UNDIRECT)
                        .setIsHiddenMistake(true).setRule(rule).addCondition(condition))
                .build();

        client.createTask(TaskGrpc.CreateTaskRequest.newBuilder().setTask(task).build());

        var saved = assertInstanceOf(TaskGraph.class, repository.findById(UUID.fromString(id)).orElseThrow());
        assertEquals(UUID.fromString(graphId), saved.getGraphId());
        assertEquals("UNDIRECT", saved.getGraphType().name());
        assertTrue(saved.getIsHiddenMistake());
        assertTrue(saved.getRule().getIsColor());
        assertTrue(saved.getRule().getIsEdit());
        assertEquals(UUID.fromString(pluginId), saved.getCondition().getFirst().getPluginId());
        assertEquals(condition.getMistakeText(), saved.getCondition().getFirst().getMistakeText());
        assertEquals(condition.getOrder(), saved.getCondition().getFirst().getOrder());

        var returned = client.getTask(TaskGrpc.GetTaskRequest.newBuilder().setId(id).build()).getTask();
        assertEquals(task.getName(), returned.getName());
        assertEquals(graph, returned.getTaskGraph().getGraph());
        assertEquals(task.getTaskGraph().getGraphType(), returned.getTaskGraph().getGraphType());
        assertEquals(task.getTaskGraph().getIsHiddenMistake(), returned.getTaskGraph().getIsHiddenMistake());
        assertEquals(rule, returned.getTaskGraph().getRule());
        assertEquals(condition, returned.getTaskGraph().getCondition(0));
        assertEquals(saved.getCreatedAt(), Instant.ofEpochSecond(returned.getCreatedAt().getSeconds(), returned.getCreatedAt().getNanos()));
    }

    @Test
    void createGraphTaskWithoutConditionsReturnsInvalidArgument() {
        var task = TaskOuterClass.Task.newBuilder()
                .setId(UUID.randomUUID().toString()).setName("Graph task")
                .setDescription("Description").setCategory("Graphs")
                .setTaskType(TaskOuterClass.TaskType.GRAPH)
                .setAuthorId(UUID.randomUUID().toString())
                .setTaskGraph(TaskOuterClass.TaskGraph.newBuilder()
                        .setGraphType(PluginOuterClass.GraphType.ANY))
                .build();

        var error = assertThrows(StatusRuntimeException.class, () -> client.createTask(
                TaskGrpc.CreateTaskRequest.newBuilder().setTask(task).build()));

        assertEquals(Status.Code.INVALID_ARGUMENT, error.getStatus().getCode());
        assertFalse(repository.existsById(UUID.fromString(task.getId())));
    }

    @Test
    void updateGraphTaskWithoutConditionsReturnsInvalidArgument() {
        String taskId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        createGraphTask(taskId, UUID.randomUUID().toString(), pluginId, "Выполняется");
        var task = TaskOuterClass.Task.newBuilder()
                .setId(taskId).setName("Updated graph task")
                .setDescription("Description").setCategory("Graphs")
                .setTaskType(TaskOuterClass.TaskType.GRAPH)
                .setAuthorId(UUID.randomUUID().toString())
                .setTaskGraph(TaskOuterClass.TaskGraph.newBuilder()
                        .setGraphType(PluginOuterClass.GraphType.ANY))
                .build();

        var error = assertThrows(StatusRuntimeException.class, () -> client.updateTask(
                TaskGrpc.UpdateTaskRequest.newBuilder().setTask(task).build()));

        assertEquals(Status.Code.INVALID_ARGUMENT, error.getStatus().getCode());
        var saved = assertInstanceOf(TaskGraph.class, repository.findById(UUID.fromString(taskId)).orElseThrow());
        assertEquals(1, saved.getCondition().size());
    }

    @Test
    void solveGraphTaskWithoutStoredConditionsReturnsFailedPrecondition() {
        String taskId = UUID.randomUUID().toString();
        createGraphTask(taskId, UUID.randomUUID().toString(), UUID.randomUUID().toString(), "Выполняется");
        var task = assertInstanceOf(TaskGraph.class, repository.findById(UUID.fromString(taskId)).orElseThrow());
        task.setCondition(null);
        repository.saveAndFlush(task);
        var solution = TaskOuterClass.Solution.newBuilder()
                .setId(UUID.randomUUID().toString())
                .setTaskId(taskId)
                .setAuthorId(UUID.randomUUID().toString())
                .setSolutionGraph(TaskOuterClass.SolutionGraph.newBuilder()
                        .addGraphs(graph(UUID.randomUUID().toString(), "vertex")))
                .build();

        var error = assertThrows(StatusRuntimeException.class, () -> client.solveTask(
                TaskGrpc.SolveTaskRequest.newBuilder().setSolution(solution).build()));

        assertEquals(Status.Code.FAILED_PRECONDITION, error.getStatus().getCode());
        assertFalse(solutionRepository.existsById(UUID.fromString(solution.getId())));
    }

    @Test
    void updateImplementationTaskPersistsAllChangedFields() {
        String id = UUID.randomUUID().toString();
        String oldPlugin = UUID.randomUUID().toString();
        String newPlugin = UUID.randomUUID().toString();
        createImplementationTask(id, oldPlugin);
        stubPlugin(newPlugin);
        var originalCreatedAt = repository.findById(UUID.fromString(id)).orElseThrow().getCreatedAt();

        var updated = TaskOuterClass.Task.newBuilder()
                .setId(id).setName("Updated name").setDescription("Updated description")
                .setCategory("Updated category").setTaskType(TaskOuterClass.TaskType.IMPLEMENTATION)
                .setAuthorId(UUID.randomUUID().toString()).setIsPublic(false)
                .setTaskImplementation(TaskOuterClass.TaskImplementation.newBuilder().setPluginId(newPlugin))
                .build();
        assertEquals(updated, client.updateTask(TaskGrpc.UpdateTaskRequest.newBuilder().setTask(updated).build()).getTask());

        var saved = assertInstanceOf(TaskImplementation.class, repository.findById(UUID.fromString(id)).orElseThrow());
        assertEquals("Updated name", saved.getName());
        assertEquals("Updated description", saved.getDescription());
        assertEquals("Updated category", saved.getCategory());
        assertFalse(saved.getIsPublic());
        assertEquals(UUID.fromString(updated.getAuthorId()), saved.getAuthorId());
        assertEquals(UUID.fromString(newPlugin), saved.getPluginId());
        assertEquals(originalCreatedAt, saved.getCreatedAt());
        assertEquals(newPlugin, client.getTask(TaskGrpc.GetTaskRequest.newBuilder().setId(id).build())
                .getTask().getTaskImplementation().getPluginId());
    }

    @Test
    void getAllAndGetByIdsReturnPersistedTasksWithFiltersAndPagination() {
        String id = UUID.randomUUID().toString();
        String otherId = UUID.randomUUID().toString();
        String graphTaskId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        createImplementationTask(id, pluginId);
        createImplementationTask(otherId, pluginId);
        createGraphTask(graphTaskId, UUID.randomUUID().toString(), pluginId, "true");

        var page = client.getAllTask(TaskGrpc.GetAllTaskRequest.newBuilder()
                .setPagination(Pagination.PaginationRequest.newBuilder().setPage(0).setPageSize(1))
                .setFilter(TaskGrpc.TaskFilter.newBuilder().setTaskType(TaskOuterClass.TaskType.IMPLEMENTATION))
                .build());
        assertEquals(1, page.getItemsCount());
        assertEquals(2, page.getPagination().getTotalCount());
        assertTrue(page.getPagination().getHasNext());
        assertEquals(pluginId, page.getItems(0).getTaskImplementation().getPluginId());

        var byIds = client.getTasksByIds(TaskGrpc.TaskIds.newBuilder().addTaskIds(id)
                .addTaskIds(otherId).addTaskIds(graphTaskId).addTaskIds(UUID.randomUUID().toString()).build());
        assertEquals(3, byIds.getTasksCount());
        assertEquals(java.util.Set.of(id, otherId, graphTaskId), byIds.getTasksList().stream()
                .map(TaskOuterClass.Task::getId).collect(java.util.stream.Collectors.toSet()));
        assertEquals("true", byIds.getTasksList().stream()
                .filter(task -> task.getId().equals(graphTaskId)).findFirst().orElseThrow()
                .getTaskGraph().getCondition(0).getValue());
    }

    @Test
    void deleteTaskRemovesPersistedTask() {
        String id = UUID.randomUUID().toString();
        createImplementationTask(id, UUID.randomUUID().toString());

        assertEquals(Empty.getDefaultInstance(), client.deleteTask(TaskGrpc.DeleteTaskRequest.newBuilder().setId(id).build()));
        assertFalse(repository.existsById(UUID.fromString(id)));
    }

    @Test
    void solveGraphPersistsGraphsAndPluginResultsAndReadRpcsReturnThem() {
        String taskId = UUID.randomUUID().toString();
        String solutionId = UUID.randomUUID().toString();
        String authorId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        String graphId = UUID.randomUUID().toString();
        createGraphTask(taskId, graphId, pluginId, "Выполняется");
        var graph = graph(graphId, "submitted vertex");
        when(graphGrpcService.createGraph(any())).thenAnswer(invocation -> GraphGrpc.CreateGraphResponse
                .newBuilder().setGraph((GraphOuterClass.Graph) invocation.getArgument(0)).build());
        when(pluginGrpcService.checkPluginSolution(eq(pluginId), anyList())).thenReturn("true");

        var submitted = TaskOuterClass.Solution.newBuilder().setId(solutionId)
                .setTaskId(taskId).setAuthorId(authorId)
                .setSolutionGraph(TaskOuterClass.SolutionGraph.newBuilder().addGraphs(graph))
                .build();
        var solved = client.solveTask(TaskGrpc.SolveTaskRequest.newBuilder().setSolution(submitted).build()).getSolution();
        verify(graphGrpcService, times(1)).createGraph(argThat(savedGraph -> authorId.equals(savedGraph.getAuthorId())));

        var saved = assertInstanceOf(SolutionGraph.class,
                solutionRepository.findById(UUID.fromString(solutionId)).orElseThrow());
        assertEquals(UUID.fromString(taskId), saved.getTaskId());
        assertEquals(UUID.fromString(authorId), saved.getAuthorId());
        assertTrue(saved.getIsCorrect());
        assertEquals(1, saved.getGraphs().size());
        assertEquals("submitted vertex", saved.getGraphs().getFirst().getVertexList().getFirst().getLabel());
        assertEquals(1, saved.getResult().size());
        assertEquals(UUID.fromString(pluginId), saved.getResult().getFirst().getPluginId());
        assertEquals("true", saved.getResult().getFirst().getValue());
        assertTrue(saved.getResult().getFirst().getIsCorrect());
        assertEquals(1, solved.getSolutionGraph().getGraphsCount());
        assertEquals("submitted vertex", solved.getSolutionGraph().getGraphs(0).getVertexList(0).getLabel());
        assertEquals("true", solved.getSolutionGraph().getPluginResults(0).getValue());
        assertEquals(saved.getCreatedAt(), Instant.ofEpochSecond(solved.getCreatedAt().getSeconds(), solved.getCreatedAt().getNanos()));

        var fetched = client.getTaskSolution(TaskGrpc.GetTaskSolutionRequest.newBuilder().setId(solutionId).build()).getSolution();
        assertEquals(solved, fetched);
        var page = client.getAllTaskSolutions(TaskGrpc.GetAllTaskSolutionsRequest.newBuilder()
                .setPagination(Pagination.PaginationRequest.newBuilder().setPage(0).setPageSize(10))
                .setTaskId(taskId).setAuthorId(authorId).setIsCorrect(true).build());
        assertEquals(1, page.getItemsCount());
        assertEquals(solved, page.getItems(0));
        assertEquals(1, page.getPagination().getTotalCount());
    }

    @Test
    void solveImplementationPersistsFileAndMapsExecutionResults() {
        String taskId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        String solutionId = UUID.randomUUID().toString();
        createImplementationTask(taskId, pluginId);
        var file = ByteString.copyFrom(new byte[]{1, 2, 3, 4});
        var testResult = PluginOuterClass.GraphTestResult.newBuilder()
                .addGraphs(graph(UUID.randomUUID().toString(), "test vertex"))
                .setOriginalTimeResult(120).setTimeResult(80)
                .setOriginalResult("expected").setResult("actual").build();
        when(pluginGrpcService.checkPluginImplementation(pluginId, file)).thenReturn(
                PluginOuterClass.ImplementationResult.newBuilder().setResult(true)
                        .addGraphTestResults(testResult).build());

        var submitted = TaskOuterClass.Solution.newBuilder().setId(solutionId)
                .setTaskId(taskId).setAuthorId(UUID.randomUUID().toString())
                .setSolutionImplementation(TaskOuterClass.SolutionImplementation.newBuilder().setFile(file))
                .build();
        var solved = client.solveTask(TaskGrpc.SolveTaskRequest.newBuilder().setSolution(submitted).build()).getSolution();

        var saved = assertInstanceOf(SolutionImplementation.class,
                solutionRepository.findById(UUID.fromString(solutionId)).orElseThrow());
        assertArrayEquals(file.toByteArray(), saved.getFile());
        assertTrue(saved.getIsCorrect());
        assertEquals(1, saved.getImplementationResult().size());
        assertEquals("test vertex", saved.getImplementationResult().getFirst().getGraphs()
                .getFirst().getVertexList().getFirst().getLabel());
        assertEquals(120L, saved.getImplementationResult().getFirst().getOriginalTimeResult());
        assertEquals("actual", saved.getImplementationResult().getFirst().getResult());
        assertEquals(file, solved.getSolutionImplementation().getFile());
        assertEquals(1, solved.getSolutionImplementation().getImplementationResultCount());
        assertEquals(120.0, solved.getSolutionImplementation().getImplementationResult(0).getOriginalTimeResult());
        assertEquals("actual", solved.getSolutionImplementation().getImplementationResult(0).getResult());
        assertEquals(solved, client.getTaskSolution(TaskGrpc.GetTaskSolutionRequest.newBuilder()
                .setId(solutionId).build()).getSolution());
    }

    @Test
    void updateGraphTaskUsesSavedGraphIdAndPersistsChangedConditions() {
        String taskId = UUID.randomUUID().toString();
        String originalGraphId = UUID.randomUUID().toString();
        String requestedGraphId = UUID.randomUUID().toString();
        String savedGraphId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        createGraphTask(taskId, originalGraphId, pluginId, "Выполняется");
        var oldCreatedAt = repository.findById(UUID.fromString(taskId)).orElseThrow().getCreatedAt();
        var savedGraph = graph(savedGraphId, "updated vertex");
        when(graphGrpcService.createGraph(any())).thenReturn(GraphGrpc.CreateGraphResponse.newBuilder()
                .setGraph(savedGraph).build());
        when(graphGrpcService.getGraphById(savedGraphId)).thenReturn(savedGraph);
        when(graphGrpcService.getGraphByIdIfPresent(savedGraphId)).thenReturn(savedGraph);

        var updated = TaskOuterClass.Task.newBuilder().setId(taskId).setName("Updated graph task")
                .setDescription("Updated description").setCategory("Updated category")
                .setTaskType(TaskOuterClass.TaskType.GRAPH)
                .setAuthorId(UUID.randomUUID().toString()).setIsPublic(true)
                .setTaskGraph(TaskOuterClass.TaskGraph.newBuilder()
                        .setGraph(graph(requestedGraphId, "updated vertex"))
                        .setGraphType(PluginOuterClass.GraphType.ANY)
                        .setIsHiddenMistake(true)
                        .setRule(TaskOuterClass.Rule.newBuilder().setIsColor(true))
                        .addCondition(TaskOuterClass.PluginInfo.newBuilder().setPluginId(pluginId)
                                .setValue("Не выполняется")
                                .setPluginType(TaskOuterClass.PluginType.GRAPH_PROPERTY)))
                .build();
        var response = client.updateTask(TaskGrpc.UpdateTaskRequest.newBuilder().setTask(updated).build()).getTask();

        verify(graphGrpcService).deleteGraph(originalGraphId);
        assertEquals(savedGraphId, response.getTaskGraph().getGraph().getId());
        assertEquals("Не выполняется", response.getTaskGraph().getCondition(0).getValue());
        var persisted = assertInstanceOf(TaskGraph.class, repository.findById(UUID.fromString(taskId)).orElseThrow());
        assertEquals(UUID.fromString(savedGraphId), persisted.getGraphId());
        assertEquals(oldCreatedAt, persisted.getCreatedAt());
        assertEquals("Updated graph task", persisted.getName());
        assertEquals(UUID.fromString(updated.getAuthorId()), persisted.getAuthorId());
        assertTrue(persisted.getIsHiddenMistake());
        assertEquals("Не выполняется", persisted.getCondition().getFirst().getValue());
        var fetched = client.getTask(TaskGrpc.GetTaskRequest.newBuilder().setId(taskId).build()).getTask();
        assertEquals(savedGraphId, fetched.getTaskGraph().getGraph().getId());
        assertEquals("Не выполняется", fetched.getTaskGraph().getCondition(0).getValue());
    }

    @Test
    void createGraphTaskUsesGraphIdReturnedByGraphService() {
        String taskId = UUID.randomUUID().toString();
        String requestedGraphId = UUID.randomUUID().toString();
        String savedGraphId = UUID.randomUUID().toString();
        String pluginId = UUID.randomUUID().toString();
        when(pluginGrpcService.getPluginsByIds(List.of(pluginId))).thenReturn(List.of(
                PluginOuterClass.Plugin.newBuilder().setId(pluginId)
                        .setGraphType(PluginOuterClass.GraphType.DIRECT).build()));
        var savedGraph = graph(savedGraphId, "saved vertex");
        when(graphGrpcService.createGraph(any())).thenReturn(GraphGrpc.CreateGraphResponse.newBuilder()
                .setGraph(savedGraph).build());
        when(graphGrpcService.getGraphById(savedGraphId)).thenReturn(savedGraph);
        when(graphGrpcService.getGraphByIdIfPresent(savedGraphId)).thenReturn(savedGraph);

        var request = TaskOuterClass.Task.newBuilder().setId(taskId).setName("New graph task")
                .setDescription("Description").setCategory("Category")
                .setTaskType(TaskOuterClass.TaskType.GRAPH)
                .setAuthorId(UUID.randomUUID().toString())
                .setTaskGraph(TaskOuterClass.TaskGraph.newBuilder()
                        .setGraph(graph(requestedGraphId, "requested vertex"))
                        .setGraphType(PluginOuterClass.GraphType.ANY)
                        .setRule(TaskOuterClass.Rule.newBuilder())
                        .addCondition(TaskOuterClass.PluginInfo.newBuilder()
                                .setPluginId(pluginId)
                                .setValue("Выполняется")
                                .setPluginType(TaskOuterClass.PluginType.GRAPH_PROPERTY)))
                .build();
        var created = client.createTask(TaskGrpc.CreateTaskRequest.newBuilder().setTask(request).build()).getTask();

        var persisted = assertInstanceOf(TaskGraph.class, repository.findById(UUID.fromString(taskId)).orElseThrow());
        assertEquals(UUID.fromString(savedGraphId), persisted.getGraphId());
        assertEquals(savedGraphId, created.getTaskGraph().getGraph().getId());
        assertEquals(savedGraphId, client.getTask(TaskGrpc.GetTaskRequest.newBuilder()
                .setId(taskId).build()).getTask().getTaskGraph().getGraph().getId());
    }

    private GraphOuterClass.Graph graph(String id, String label) {
        return GraphOuterClass.Graph.newBuilder().setId(id).setVertexCount(1)
                .setEdgeCount(0).setIsDirect(false)
                .addVertexList(GraphOuterClass.Vertex.newBuilder().setId(1)
                        .setLabel(label).setWeight(3).setXCoordinate(4).setYCoordinate(5)
                        .setColor(GraphOuterClass.Color.BLUE))
                .build();
    }

    private void createGraphTask(String taskId, String graphId, String pluginId, String expectedValue) {
        when(pluginGrpcService.getPluginsByIds(List.of(pluginId))).thenReturn(List.of(
                PluginOuterClass.Plugin.newBuilder().setId(pluginId).setGraphType(PluginOuterClass.GraphType.ANY).build()));
        var graph = graph(graphId, "task vertex");
        when(graphGrpcService.getGraphById(graphId)).thenReturn(graph);
        when(graphGrpcService.getGraphByIdIfPresent(graphId)).thenReturn(graph);
        when(graphGrpcService.createGraph(any())).thenReturn(GraphGrpc.CreateGraphResponse.newBuilder()
                .setGraph(graph).build());
        var task = TaskOuterClass.Task.newBuilder().setId(taskId).setName("Graph task")
                .setDescription("Description").setCategory("Category")
                .setTaskType(TaskOuterClass.TaskType.GRAPH)
                .setAuthorId(UUID.randomUUID().toString())
                .setTaskGraph(TaskOuterClass.TaskGraph.newBuilder().setGraph(graph)
                        .setGraphType(PluginOuterClass.GraphType.ANY)
                        .setRule(TaskOuterClass.Rule.newBuilder().setIsEdit(true))
                        .addCondition(TaskOuterClass.PluginInfo.newBuilder().setPluginId(pluginId)
                                .setValue(expectedValue).setPluginType(TaskOuterClass.PluginType.GRAPH_PROPERTY)))
                .build();
        client.createTask(TaskGrpc.CreateTaskRequest.newBuilder().setTask(task).build());
    }

    private void stubPlugin(String pluginId) {
        when(pluginGrpcService.getPluginsByIds(List.of(pluginId))).thenReturn(List.of(
                PluginOuterClass.Plugin.newBuilder().setId(pluginId).build()));
    }

    private void createImplementationTask(String id, String pluginId) {
        stubPlugin(pluginId);
        var task = TaskOuterClass.Task.newBuilder().setId(id).setName("Task " + id)
                .setDescription("Description").setCategory("Category")
                .setTaskType(TaskOuterClass.TaskType.IMPLEMENTATION)
                .setAuthorId(UUID.randomUUID().toString()).setIsPublic(true)
                .setTaskImplementation(TaskOuterClass.TaskImplementation.newBuilder().setPluginId(pluginId))
                .build();
        client.createTask(TaskGrpc.CreateTaskRequest.newBuilder().setTask(task).build());
    }
}
