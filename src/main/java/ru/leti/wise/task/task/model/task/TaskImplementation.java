package ru.leti.wise.task.task.model.task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.UUID;

@Data
@Entity
@Table(name = "task_implementation")
@EqualsAndHashCode(callSuper = true)
public class TaskImplementation extends Task {

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "graphs")
    private List<UUID> graphs; // TODO: сейчас в плагинах генерируются случайные графы

    @Column(name = "plugin_id")
    private UUID pluginId;
}
