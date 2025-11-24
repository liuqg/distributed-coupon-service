package com.example.coupon.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "user")
public class User extends BaseEntity {

    public enum UserStatus {
        ACTIVE, INACTIVE, BANNED, SUSPENDED
    }

    @Column(name = "username", nullable = false, unique = true, length = 64)
    private String username;

    @Column(name = "email", nullable = false, unique = true, length = 128)
    private String email;

    @Column(name = "phone", length = 32)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private UserStatus status;

    @Column(name = "credit_score")
    private Integer creditScore;

    // Business methods
    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean canUseCoupons() {
        return isActive() && creditScore != null && creditScore >= 500;
    }
}
