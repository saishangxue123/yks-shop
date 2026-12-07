package com.yks.shop.order;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface OrderLineRepository extends JpaRepository<OrderLine, Long> {

    List<OrderLine> findByOrderNoOrderByIdAsc(String orderNo);

    List<OrderLine> findByOrderNoIn(Collection<String> orderNos);
}
