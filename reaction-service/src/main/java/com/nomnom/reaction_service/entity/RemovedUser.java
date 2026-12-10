package com.nomnom.reaction_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "removed_users")
public class RemovedUser {

    @Id
    private Long id;
}
