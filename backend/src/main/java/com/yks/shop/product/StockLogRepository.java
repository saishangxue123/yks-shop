package com.yks.shop.product;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StockLogRepository extends JpaRepository<StockLog, Long> {

    List<StockLog> findByBizNoAndSkuIdOrderByIdAsc(String bizNo, String skuId);

    @Query("""
            select l from StockLog l
            where (:skuId is null or l.skuId = :skuId)
              and (:bizNo is null or l.bizNo = :bizNo)
            """)
    Page<StockLog> search(@Param("skuId") String skuId, @Param("bizNo") String bizNo, Pageable pageable);
}
