package com.yks.shop.agent;

import com.yks.shop.auth.AuthContext;
import com.yks.shop.auth.RequireLogin;
import com.yks.shop.common.api.ApiResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AgentController {

    private final ShopAgentService agent;

    public AgentController(ShopAgentService agent) {
        this.agent = agent;
    }

    @GetMapping("/api/mall/agent/history")
    @RequireLogin
    public ApiResult<List<ShopAgentService.TranscriptTurn>> history() {
        return ApiResult.ok(agent.history(AuthContext.userId()));
    }

    @PostMapping("/api/mall/agent/chat")
    @RequireLogin
    public ApiResult<AgentReply> chat(@Valid @RequestBody ChatRequest request) {
        return ApiResult.ok(agent.chat(AuthContext.userId(), request.message()));
    }

    public record ChatRequest(@NotBlank(message = "请输入内容") String message) {
    }
}
