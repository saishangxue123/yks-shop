package com.yks.shop.agent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentChatRecordRepository extends JpaRepository<AgentChatRecord, Long> {

    List<AgentChatRecord> findByUserIdOrderByIdAsc(Long userId);
}
