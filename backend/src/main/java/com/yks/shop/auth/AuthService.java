package com.yks.shop.auth;

import com.yks.shop.common.api.BizException;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private final ShopUserRepository users;
    private final Map<String, Long> tokens = new ConcurrentHashMap<>();

    public AuthService(ShopUserRepository users) {
        this.users = users;
    }

    public LoginResult login(String username, String password, String portal) {
        ShopUser user = users.findByUsername(username.trim())
                .orElseThrow(() -> new BizException("账号或密码错误"));
        if (!user.getPassword().equals(password)) {
            throw new BizException("账号或密码错误");
        }
        if ("admin".equals(portal) && !"ADMIN".equals(user.getRole())) {
            throw new BizException("没有运营权限");
        }
        if ("mall".equals(portal) && !"USER".equals(user.getRole())) {
            throw new BizException("请使用买家账号");
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, user.getId());
        return new LoginResult(token, UserView.from(user));
    }

    public void logout(String token) {
        if (token != null) {
            tokens.remove(token);
        }
    }

    public Optional<ShopUser> authenticate(String token) {
        Long userId = tokens.get(token);
        if (userId == null) {
            return Optional.empty();
        }
        return users.findById(userId);
    }

    public record UserView(Long id, String username, String nickname, String role) {
        public static UserView from(ShopUser user) {
            return new UserView(user.getId(), user.getUsername(), user.getNickname(), user.getRole());
        }
    }

    public record LoginResult(String token, UserView user) {
    }
}
