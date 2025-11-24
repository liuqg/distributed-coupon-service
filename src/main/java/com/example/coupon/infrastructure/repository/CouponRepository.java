package com.example.coupon.infrastructure.repository;

import com.example.coupon.domain.entity.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    /**
     * 通过优惠券码查询优惠券，使用悲观锁
     * @param couponCode 优惠券码
     * @return 优惠券信息
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Coupon c WHERE c.couponCode = :couponCode")
    Optional<Coupon> findByCouponCodeWithLock(@Param("couponCode") String couponCode);

    /**
     * 通过优惠券码查询优惠券
     * @param couponCode 优惠券码
     * @return 优惠券信息
     */
    Optional<Coupon> findByCouponCode(@Param("couponCode") String couponCode);

    /**
     * 查询用户是否已经使用过该优惠券
     * @param userId 用户ID
     * @param couponCode 优惠券码
     * @return 是否使用过
     */
    @Query("SELECT COUNT(oc) > 0 FROM OrderCoupon oc WHERE oc.coupon.couponCode = :couponCode AND oc.order.userId = :userId")
    boolean existsByUserIdAndCouponCode(@Param("userId") Long userId, @Param("couponCode") String couponCode);
}
