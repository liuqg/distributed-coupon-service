package com.example.coupon.infrastructure.repository;

import com.example.coupon.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
