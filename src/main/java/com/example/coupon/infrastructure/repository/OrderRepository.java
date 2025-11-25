package com.example.coupon.infrastructure.repository;

import com.example.coupon.domain.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    /**
     * 根据订单号查询订单
     * @param orderNo 订单号
     * @return 订单信息
     */
    Optional<Order> findByOrderNo(String orderNo);
}
