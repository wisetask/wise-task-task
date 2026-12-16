package ru.leti.wise.task.task.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import ru.leti.wise.task.task.model.task.Task;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Entity
@Table(name = "catalog")
public class Catalog {
    @Id
    private UUID id;

    private String name;

    private String description;

    @Column(name = "author_id")
    private UUID authorId;

    @OneToMany(mappedBy = "catalog") // нужно скорректировать таблицы
    private List<Task> tasks;

    @Column(name = "created_at")
    @CreationTimestamp
    private Instant createdAt;

    @Column(name = "updated_at")
    @UpdateTimestamp
    private Instant updatedAt;
}
