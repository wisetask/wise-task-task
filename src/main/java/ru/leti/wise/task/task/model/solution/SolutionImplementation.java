package ru.leti.wise.task.task.model.solution;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ru.leti.wise.task.graph.model.Graph;

import java.util.List;
import java.util.UUID;

@Data
@Entity
@Table(name = "solution_implementation")
@EqualsAndHashCode(callSuper = true)
public class SolutionImplementation extends Solution {
    private byte[] file;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<GraphResult> implementationResult;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class GraphResult {
        private List<Graph> graphs;
        private Long originalTimeResult;
        private Long timeResult;
        private String originalResult;
        private String result;
    }
}

