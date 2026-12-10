package com.nomnom.ingredient_service.entity;

import jakarta.persistence.Index;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.DynamicUpdate;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@DynamicUpdate
@SQLRestriction("will_removed_at IS NULL")
@Table(name = "ingredients", indexes = @Index(name = "idx_ingredients_will_removed_at", columnList = "will_removed_at"))
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class IngredientEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "id")
    private Long id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "title", nullable = false, unique = true)
    private String title;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "preview_url")
    private String previewUrl;

    @Column(name = "will_removed_at", updatable = false)
    private Instant willRemovedAt;
}
