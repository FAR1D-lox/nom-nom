package com.nomnom.recommendation_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "recommendation_recipes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class CatalogRecipe {

    @Id
    private Long id;

    @Column(name = "event_id", nullable = false)
    private long eventId;

    @Column(nullable = false)
    private boolean visible;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "author_id")
    private Long authorId;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> dishTypes;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> dietTypes;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> dishTastes;
}
