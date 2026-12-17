package com.nomnom.complaint_service.entity;

import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.enums.ComplaintType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "complaints")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ComplaintEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "complained_id", nullable = false)
    private Long complainedId;

    private Long recipeId;

    @Enumerated(value = EnumType.STRING)
    @Column(nullable = false)
    private ComplaintType type;

    @Enumerated(value = EnumType.STRING)
    @Column(nullable = false)
    private ComplaintStatus status;

    private String message;

    @CreationTimestamp
    @Column(name = "complained_at")
    private Instant complainedAt;
}
