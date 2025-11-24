package com.example.coupon.infrastructure.repository;

import com.example.coupon.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * 通过用户ID查询用户
     * @param userId 用户ID
     * @return 用户信息
     */
    Optional<User> findById(Long userId);
}
