package com.yks.shop;

import com.yks.shop.auth.AuthService;
import com.yks.shop.auth.AuthSessionRepository;
import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.auth.SmsCode;
import com.yks.shop.auth.SmsCodeRepository;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.seed.AccountAuthUpgrade;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class AuthFlowTest {

    @Autowired
    private AuthService auth;
    @Autowired
    private ShopUserRepository users;
    @Autowired
    private AuthSessionRepository sessions;
    @Autowired
    private SmsCodeRepository smsCodes;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void passwordLoginIssuesRefreshableSession() {
        ShopUser demo = users.findByUsername("demo").orElseThrow();
        assertTrue(demo.getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("demo123", demo.getPassword()));
        assertEquals(AccountAuthUpgrade.DEMO_PHONE, demo.getPhone());

        BizException wrong = assertThrows(BizException.class, () -> auth.login("demo", "wrong", "mall"));
        assertEquals("账号或密码错误", wrong.getMessage());
        BizException adminOnMall = assertThrows(BizException.class, () -> auth.login("admin", "admin123", "mall"));
        assertEquals("请使用买家账号", adminOnMall.getMessage());

        AuthService.LoginResult login = auth.login("demo", "demo123", "mall");
        assertEquals("demo", login.user().username());
        assertTrue(auth.authenticate(login.accessToken()).isPresent());

        var session = sessions.findByAccessToken(login.accessToken()).orElseThrow();
        session.setAccessExpireAt(Times.nowDateTime().minusSeconds(1));
        assertTrue(auth.authenticate(login.accessToken()).isEmpty());

        AuthService.LoginResult refreshed = auth.refresh(login.refreshToken(), "mall");
        assertTrue(auth.authenticate(refreshed.accessToken()).isPresent());
        assertTrue(auth.authenticate(login.accessToken()).isEmpty());
        assertThrows(BizException.class, () -> auth.refresh(login.refreshToken(), "mall"));
        assertThrows(BizException.class, () -> auth.refresh(refreshed.refreshToken(), "admin"));
        assertTrue(auth.authenticate(refreshed.accessToken()).isPresent());

        auth.logout(refreshed.accessToken());
        assertTrue(auth.authenticate(refreshed.accessToken()).isEmpty());
        assertThrows(BizException.class, () -> auth.refresh(refreshed.refreshToken(), "mall"));

        AuthService.LoginResult admin = auth.login("admin", "admin123", "admin");
        assertEquals("ADMIN", admin.user().role());
        assertTrue(auth.authenticate(admin.accessToken()).isPresent());
    }

    @Test
    void smsLoginBindsExistingUserAndRegistersNewPhone() {
        AuthService.SmsSendResult sent = auth.sendSms(AccountAuthUpgrade.DEMO_PHONE);
        assertEquals(6, sent.code().length());
        BizException cooldown = assertThrows(BizException.class, () -> auth.sendSms(AccountAuthUpgrade.DEMO_PHONE));
        assertEquals("请稍后再获取验证码", cooldown.getMessage());

        AuthService.LoginResult demo = auth.loginBySms(AccountAuthUpgrade.DEMO_PHONE, sent.code());
        assertEquals("demo", demo.user().username());
        assertTrue(auth.authenticate(demo.accessToken()).isPresent());

        String phone = "13900004444";
        AuthService.SmsSendResult created = auth.sendSms(phone);
        String wrong = "000000".equals(created.code()) ? "000001" : "000000";
        assertEquals("验证码错误", assertThrows(BizException.class, () -> auth.loginBySms(phone, wrong)).getMessage());
        AuthService.LoginResult first = auth.loginBySms(phone, created.code());
        assertEquals(phone, first.user().username());
        assertEquals("买家4444", first.user().nickname());
        assertEquals("USER", first.user().role());
        ShopUser saved = users.findByPhone(phone).orElseThrow();
        assertTrue(saved.getPassword().startsWith("$2"));
        assertFalse(passwordEncoder.matches("13900004444", saved.getPassword()));

        age(phone);
        AuthService.SmsSendResult again = auth.sendSms(phone);
        AuthService.LoginResult second = auth.loginBySms(phone, again.code());
        assertEquals(first.user().id(), second.user().id());
    }

    @Test
    void smsCodeExpiresAndLocksAfterRepeatedFailures() {
        String phone = "13900005555";
        AuthService.SmsSendResult sent = auth.sendSms(phone);
        SmsCode code = smsCodes.findFirstByPhoneOrderByIdDesc(phone).orElseThrow();
        code.setExpireAt(Times.nowDateTime().minusSeconds(1));
        assertEquals("验证码已过期，请重新获取",
                assertThrows(BizException.class, () -> auth.loginBySms(phone, sent.code())).getMessage());

        age(phone);
        AuthService.SmsSendResult fresh = auth.sendSms(phone);
        String wrong = "000000".equals(fresh.code()) ? "000001" : "000000";
        for (int i = 0; i < 4; i++) {
            assertEquals("验证码错误", assertThrows(BizException.class, () -> auth.loginBySms(phone, wrong)).getMessage());
        }
        assertEquals("验证码已失效，请重新获取",
                assertThrows(BizException.class, () -> auth.loginBySms(phone, wrong)).getMessage());
        assertEquals("请先获取验证码",
                assertThrows(BizException.class, () -> auth.loginBySms(phone, fresh.code())).getMessage());
        assertEquals("请填写正确的手机号",
                assertThrows(BizException.class, () -> auth.sendSms("12345")).getMessage());
    }

    private void age(String phone) {
        SmsCode latest = smsCodes.findFirstByPhoneOrderByIdDesc(phone).orElseThrow();
        latest.setCreatedAt(Times.nowDateTime().minusMinutes(2));
    }
}
