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
     * 通过商品ID查询库存，使用悲观锁
     * @param productId 商品ID
     * @return 库存信息
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.productId = :productId")
    Optional<Inventory> findByProductIdWithLock(@Param("productId") Long productId);

    /**
     * 通过商品ID查询库存
     * @param productId 商品ID
     * @return 库存信息
     */
    Optional<Inventory> findByProductId(@Param("productId") Long productId);

    /**
     * 通过商品ID列表查询库存
     * @param productIds 商品ID列表
     * @return 库存信息列表
     */
    List<Inventory> findByProductIdIn(@Param("productIds") List<Long> productIds);

    /**
     * 批量查询带锁的库存信息
     * @param productIds 商品ID列表
     * @return 库存信息列表
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.productId IN :productIds")
    List<Inventory> findByProductIdInWithLock(@Param("productIds") List<Long> productIds);
}
