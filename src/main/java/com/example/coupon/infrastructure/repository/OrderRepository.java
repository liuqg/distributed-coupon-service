package com.example.coupon.infrastructure.repository;

import com.example.coupon.domain.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /**
     * 通过订单号查询订单
     * @param orderNumber 订单号
     * @return 订单信息
     */
    Optional<Order> findByOrderNumber(@Param("orderNumber") String orderNumber);

    /**
     * 查询订单是否已经使用了某个优惠券
     * @param orderNumber 订单号
     * @param couponCode 优惠券码
     * @return 是否使用过
     */
    @Query("SELECT COUNT(oc) > 0 FROM OrderCoupon oc WHERE oc.order.orderNumber = :orderNumber AND oc.couponCode = :couponCode")
    boolean existsByOrderNumberAndCouponCode(@Param("orderNumber") String orderNumber, @Param("couponCode") String couponCode);
}
