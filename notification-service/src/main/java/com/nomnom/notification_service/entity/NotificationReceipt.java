package com.nomnom.notification_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "notification_receipts")
public class NotificationReceipt {

    @Id
    private String id;
}
