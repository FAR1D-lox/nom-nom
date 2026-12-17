package com.nomnom.authorization_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "account_setup")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountSetup {

    @Id
    private Integer id;
}
