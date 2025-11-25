package com.example.coupon.infrastructure.repository;

import com.example.coupon.domain.entity.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {
    /**
     * 根据商品ID查询库存，并加悲观锁
     * @param productId 商品ID
     * @return 库存信息
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.productId = :productId")
    Optional<Inventory> findByProductIdWithLock(@Param("productId") Long productId);

    /**
     * 根据商品ID列表查询库存
     * @param productIds 商品ID列表
     * @return 库存信息列表
     */
    List<Inventory> findByProductIdIn(List<Long> productIds);
}
