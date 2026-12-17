package com.nomnom.authorization_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "recovery_challenges")
@Getter
@Setter
public class RecoveryChallenge {

    @Id
    private Long userId;

    private Long recipeId;

    @Column(nullable = false)
    private String codeHash;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant resendAfter;

    @Column(nullable = false)
    private int attemptsLeft;

    @Column(nullable = false)
    private Instant requestWindowEndsAt;

    @Column(nullable = false)
    private int codesIssued;

    private Long deletionId;

    private Boolean passwordReset;
}
