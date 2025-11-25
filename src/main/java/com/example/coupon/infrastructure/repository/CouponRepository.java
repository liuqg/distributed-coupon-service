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
     * 根据优惠券代码查询优惠券，并加悲观锁
     * @param couponCode 优惠券代码
     * @return 优惠券信息
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Coupon c WHERE c.couponCode = :couponCode")
    Optional<Coupon> findByCouponCodeWithLock(@Param("couponCode") String couponCode);

    /**
     * 根据优惠券代码和用户ID查询优惠券
     * @param couponCode 优惠券代码
     * @param userId 用户ID
     * @return 优惠券信息
     */
    Optional<Coupon> findByCouponCodeAndUserId(@Param("couponCode") String couponCode, @Param("userId") Long userId);
}
