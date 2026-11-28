package ru.leti.wise.task.task.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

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

    private String catalog;

    @Column(name = "author_id")
    private UUID authorId;

    @ElementCollection
    private List<UUID> studentIds;

    @ElementCollection
    @CollectionTable(name = "task_catalog", joinColumns = @JoinColumn(name = "catalog_id"))
    @Column(name = "task_id")
    private List<UUID> taskIds;

    @Column(name = "created_at")
    @CreationTimestamp
    private Instant createdAt;

    @Column(name = "updated_at")
    @UpdateTimestamp
    private Instant updatedAt;
}
