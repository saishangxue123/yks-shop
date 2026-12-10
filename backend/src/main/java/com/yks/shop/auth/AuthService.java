package com.yks.shop.auth;

import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AuthService {

    static final int ACCESS_TTL_SECONDS = 2 * 60 * 60;
    static final int REFRESH_TTL_DAYS = 7;
    static final int SMS_TTL_SECONDS = 300;
    static final int SMS_COOLDOWN_SECONDS = 60;
    static final int SMS_MAX_ATTEMPTS = 5;

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");

    private final ShopUserRepository users;
    private final AuthSessionRepository sessions;
    private final SmsCodeRepository smsCodes;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public AuthService(ShopUserRepository users,
                       AuthSessionRepository sessions,
                       SmsCodeRepository smsCodes,
                       PasswordEncoder passwordEncoder) {
        this.users = users;
        this.sessions = sessions;
        this.smsCodes = smsCodes;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public LoginResult login(String username, String password, String portal) {
        requirePortal(portal);
        ShopUser user = users.findByUsername(username == null ? "" : username.trim()).orElse(null);
        if (user == null || !passwordEncoder.matches(password == null ? "" : password, user.getPassword())) {
            throw new BizException("账号或密码错误");
        }
        assertRole(user, portal);
        return issue(user, portal);
    }

    @Transactional
    public SmsSendResult sendSms(String phone) {
        String normalized = requirePhone(phone);
        smsCodes.findFirstByPhoneOrderByIdDesc(normalized).ifPresent(latest -> {
            LocalDateTime sentAt = latest.getCreatedAt();
            if (sentAt != null && sentAt.plusSeconds(SMS_COOLDOWN_SECONDS).isAfter(Times.nowDateTime())) {
                throw new BizException("请稍后再获取验证码");
            }
        });
        for (SmsCode open : smsCodes.findByPhoneAndConsumedFalse(normalized)) {
            open.setConsumed(true);
        }
        SmsCode sms = new SmsCode();
        sms.setPhone(normalized);
        sms.setCode(newSmsCode());
        sms.setExpireAt(Times.nowDateTime().plusSeconds(SMS_TTL_SECONDS));
        smsCodes.save(sms);
        return new SmsSendResult(normalized, sms.getCode(), SMS_TTL_SECONDS);
    }

    @Transactional(noRollbackFor = BizException.class)
    public LoginResult loginBySms(String phone, String code) {
        String normalized = requirePhone(phone);
        String input = code == null ? "" : code.trim();
        SmsCode sms = smsCodes.findFirstByPhoneAndConsumedFalseOrderByIdDesc(normalized)
                .orElseThrow(() -> new BizException("请先获取验证码"));
        if (!sms.getExpireAt().isAfter(Times.nowDateTime())) {
            sms.setConsumed(true);
            throw new BizException("验证码已过期，请重新获取");
        }
        if (!sms.getCode().equals(input)) {
            sms.setAttempts(sms.getAttempts() + 1);
            if (sms.getAttempts() >= SMS_MAX_ATTEMPTS) {
                sms.setConsumed(true);
                throw new BizException("验证码已失效，请重新获取");
            }
            throw new BizException("验证码错误");
        }
        sms.setConsumed(true);
        ShopUser user = users.findByPhone(normalized).orElseGet(() -> registerByPhone(normalized));
        assertRole(user, "mall");
        return issue(user, "mall");
    }

    @Transactional(noRollbackFor = BizException.class)
    public LoginResult refresh(String refreshToken, String portal) {
        requirePortal(portal);
        AuthSession session = sessions.findByRefreshToken(refreshToken == null ? "" : refreshToken.trim())
                .orElseThrow(() -> new BizException("登录已过期，请重新登录"));
        if (!session.getPortal().equals(portal)) {
            throw new BizException("登录已过期，请重新登录");
        }
        if (!session.getRefreshExpireAt().isAfter(Times.nowDateTime())) {
            sessions.delete(session);
            throw new BizException("登录已过期，请重新登录");
        }
        ShopUser user = users.findById(session.getUserId())
                .orElseThrow(() -> new BizException("登录已过期，请重新登录"));
        LocalDateTime now = Times.nowDateTime();
        session.setAccessToken(newToken());
        session.setRefreshToken(newToken());
        session.setAccessExpireAt(now.plusSeconds(ACCESS_TTL_SECONDS));
        session.setRefreshExpireAt(now.plusDays(REFRESH_TTL_DAYS));
        return new LoginResult(session.getAccessToken(), session.getRefreshToken(), ACCESS_TTL_SECONDS, UserView.from(user));
    }

    @Transactional
    public void logout(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return;
        }
        sessions.findByAccessToken(accessToken.trim()).ifPresent(sessions::delete);
    }

    @Transactional(readOnly = true)
    public Optional<ShopUser> authenticate(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return Optional.empty();
        }
        AuthSession session = sessions.findByAccessToken(accessToken.trim()).orElse(null);
        if (session == null || !session.getAccessExpireAt().isAfter(Times.nowDateTime())) {
            return Optional.empty();
        }
        return users.findById(session.getUserId());
    }

    private ShopUser registerByPhone(String phone) {
        if (users.findByUsername(phone).isPresent()) {
            throw new BizException("该手机号已注册");
        }
        ShopUser user = new ShopUser();
        user.setUsername(phone);
        user.setPhone(phone);
        user.setNickname("买家" + phone.substring(phone.length() - 4));
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setRole("USER");
        return users.save(user);
    }

    private LoginResult issue(ShopUser user, String portal) {
        LocalDateTime now = Times.nowDateTime();
        AuthSession session = new AuthSession();
        session.setUserId(user.getId());
        session.setPortal(portal);
        session.setAccessToken(newToken());
        session.setRefreshToken(newToken());
        session.setAccessExpireAt(now.plusSeconds(ACCESS_TTL_SECONDS));
        session.setRefreshExpireAt(now.plusDays(REFRESH_TTL_DAYS));
        sessions.save(session);
        return new LoginResult(session.getAccessToken(), session.getRefreshToken(), ACCESS_TTL_SECONDS, UserView.from(user));
    }

    private void assertRole(ShopUser user, String portal) {
        if ("admin".equals(portal) && !"ADMIN".equals(user.getRole())) {
            throw new BizException("没有运营权限");
        }
        if ("mall".equals(portal) && !"USER".equals(user.getRole())) {
            throw new BizException("请使用买家账号");
        }
    }

    private void requirePortal(String portal) {
        if (!"mall".equals(portal) && !"admin".equals(portal)) {
            throw new BizException("登录入口不正确");
        }
    }

    private String requirePhone(String phone) {
        String normalized = phone == null ? "" : phone.trim();
        if (!PHONE.matcher(normalized).matches()) {
            throw new BizException("请填写正确的手机号");
        }
        return normalized;
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(Character.forDigit((value >> 4) & 0xf, 16));
            builder.append(Character.forDigit(value & 0xf, 16));
        }
        return builder.toString();
    }

    private String newSmsCode() {
        return String.format("%06d", random.nextInt(1_000_000));
    }

    public record UserView(Long id, String username, String nickname, String role, String phone) {
        public static UserView from(ShopUser user) {
            return new UserView(user.getId(), user.getUsername(), user.getNickname(), user.getRole(), user.getPhone());
        }
    }

    public record LoginResult(String accessToken, String refreshToken, long expiresIn, UserView user) {
    }

    public record SmsSendResult(String phone, String code, int expireSeconds) {
    }
}
