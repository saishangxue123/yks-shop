package com.yks.shop.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SmsCodeRepository extends JpaRepository<SmsCode, Long> {

    Optional<SmsCode> findFirstByPhoneOrderByIdDesc(String phone);

    Optional<SmsCode> findFirstByPhoneAndConsumedFalseOrderByIdDesc(String phone);

    List<SmsCode> findByPhoneAndConsumedFalse(String phone);
}
