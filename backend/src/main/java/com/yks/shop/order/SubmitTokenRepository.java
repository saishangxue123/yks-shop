package com.yks.shop.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface SubmitTokenRepository extends JpaRepository<SubmitToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from SubmitToken t where t.token = ?1")
    Optional<SubmitToken> lockByToken(String token);
}
