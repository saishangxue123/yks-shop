package com.yks.shop.marketing;

import com.yks.shop.auth.ShopUser;
import com.yks.shop.auth.ShopUserRepository;
import com.yks.shop.common.Labels;
import com.yks.shop.common.Times;
import com.yks.shop.common.api.BizException;
import com.yks.shop.common.api.PageData;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CouponIssueTaskService {

    public static final int MAX_USERS = 100;

    private final CouponIssueTaskRepository tasks;
    private final CouponIssueItemRepository items;
    private final CouponTemplateRepository templates;
    private final CouponService coupons;
    private final ShopUserRepository users;

    public CouponIssueTaskService(CouponIssueTaskRepository tasks,
                                  CouponIssueItemRepository items,
                                  CouponTemplateRepository templates,
                                  CouponService coupons,
                                  ShopUserRepository users) {
        this.tasks = tasks;
        this.items = items;
        this.templates = templates;
        this.coupons = coupons;
        this.users = users;
    }

    public PageData<TaskRow> page(int page, int size) {
        List<TaskRow> rows = tasks.findAll().stream()
                .sorted(Comparator.comparing(CouponIssueTask::getId).reversed())
                .map(task -> toRow(task, templateOf(task.getTemplateId())))
                .toList();
        return PageData.slice(rows, page, size);
    }

    public TaskDetail detail(Long taskId) {
        CouponIssueTask task = require(taskId);
        return toDetail(task);
    }

    @Transactional
    public TaskDetail create(TaskRequest request) {
        CouponTemplate template = templates.findById(request.templateId())
                .orElseThrow(() -> new BizException("优惠券不存在"));
        if (!"CROWD".equals(template.promotionTypeValue())) {
            throw new BizException("只有人群灌券可以创建发券任务");
        }
        String now = Times.now();
        if (!"RUNNING".equals(Labels.couponPhase(template.getStatus(), template.getStartTime(), template.getEndTime(), now))) {
            throw new BizException("优惠券不在发放时间");
        }
        List<Long> userIds = normalize(request.userIds());
        CouponIssueTask task = new CouponIssueTask();
        task.setName(request.name().trim());
        task.setTemplateId(template.getId());
        task.setTotalCount(userIds.size());
        task.setSuccessCount(0);
        task.setFailCount(0);
        task.setStatus("ALL_FAILED");
        tasks.save(task);
        for (Long userId : userIds) {
            CouponIssueItem item = new CouponIssueItem();
            item.setTaskId(task.getId());
            item.setUserId(userId);
            apply(item, coupons.tryGrant(template.getId(), userId, false));
            items.save(item);
        }
        refresh(task);
        return toDetail(task);
    }

    @Transactional
    public TaskDetail retry(Long taskId) {
        CouponIssueTask task = require(taskId);
        List<CouponIssueItem> failed = items.findByTaskIdOrderByIdAsc(taskId).stream()
                .filter(item -> "FAILED".equals(item.getStatus()))
                .toList();
        if (failed.isEmpty()) {
            throw new BizException("没有可重试的用户");
        }
        for (CouponIssueItem item : failed) {
            apply(item, coupons.tryGrant(task.getTemplateId(), item.getUserId(), false));
        }
        refresh(task);
        return toDetail(task);
    }

    private void apply(CouponIssueItem item, CouponService.GrantResult result) {
        if (result.ok()) {
            item.setStatus("SUCCESS");
            item.setFailReason(null);
            item.setInstanceId(result.instanceId());
        } else {
            item.setStatus("FAILED");
            item.setFailReason(result.reason());
            item.setInstanceId(null);
        }
    }

    private void refresh(CouponIssueTask task) {
        List<CouponIssueItem> all = items.findByTaskIdOrderByIdAsc(task.getId());
        int success = (int) all.stream().filter(item -> "SUCCESS".equals(item.getStatus())).count();
        int fail = all.size() - success;
        task.setTotalCount(all.size());
        task.setSuccessCount(success);
        task.setFailCount(fail);
        if (fail == 0) {
            task.setStatus("ALL_SUCCESS");
        } else if (success == 0) {
            task.setStatus("ALL_FAILED");
        } else {
            task.setStatus("PARTIAL");
        }
    }

    private List<Long> normalize(List<Long> userIds) {
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        if (userIds != null) {
            for (Long userId : userIds) {
                if (userId != null) {
                    unique.add(userId);
                }
            }
        }
        if (unique.isEmpty()) {
            throw new BizException("请选择发放用户");
        }
        if (unique.size() > MAX_USERS) {
            throw new BizException("一次最多发放 " + MAX_USERS + " 人");
        }
        return new ArrayList<>(unique);
    }

    private CouponIssueTask require(Long taskId) {
        return tasks.findById(taskId).orElseThrow(() -> new BizException("发券任务不存在"));
    }

    private CouponTemplate templateOf(Long templateId) {
        return templates.findById(templateId).orElse(null);
    }

    private TaskRow toRow(CouponIssueTask task, CouponTemplate template) {
        return new TaskRow(
                task.getId(),
                task.getName(),
                task.getTemplateId(),
                template == null ? "" : template.getName(),
                template == null ? "PUBLIC" : template.promotionTypeValue(),
                Labels.promotion(template == null ? "PUBLIC" : template.promotionTypeValue()),
                task.getTotalCount(),
                task.getSuccessCount(),
                task.getFailCount(),
                task.getStatus(),
                Labels.issueTaskStatus(task.getStatus()),
                Times.format(task.getCreatedAt())
        );
    }

    private TaskDetail toDetail(CouponIssueTask task) {
        CouponTemplate template = templateOf(task.getTemplateId());
        Map<Long, ShopUser> userMap = users.findAll().stream()
                .collect(Collectors.toMap(ShopUser::getId, Function.identity(), (a, b) -> a));
        List<ItemRow> rows = items.findByTaskIdOrderByIdAsc(task.getId()).stream()
                .map(item -> {
                    ShopUser user = userMap.get(item.getUserId());
                    return new ItemRow(
                            item.getId(),
                            item.getUserId(),
                            user == null ? "" : user.getUsername(),
                            user == null ? "" : user.getNickname(),
                            item.getStatus(),
                            "SUCCESS".equals(item.getStatus()) ? "成功" : "失败",
                            item.getFailReason()
                    );
                })
                .toList();
        TaskRow row = toRow(task, template);
        return new TaskDetail(row.id(), row.name(), row.templateId(), row.templateName(), row.promotionType(),
                row.promotionText(), row.totalCount(), row.successCount(), row.failCount(), row.status(),
                row.statusText(), row.createdAt(), rows);
    }

    public record TaskRequest(
            @NotNull(message = "请选择优惠券") Long templateId,
            @NotBlank(message = "请填写任务名称") @Size(max = 64, message = "任务名称最多 64 个字") String name,
            @NotEmpty(message = "请选择发放用户") List<Long> userIds
    ) {
    }

    public record TaskRow(
            Long id,
            String name,
            Long templateId,
            String templateName,
            String promotionType,
            String promotionText,
            int totalCount,
            int successCount,
            int failCount,
            String status,
            String statusText,
            String createdAt
    ) {
    }

    public record ItemRow(
            Long id,
            Long userId,
            String username,
            String nickname,
            String status,
            String statusText,
            String failReason
    ) {
    }

    public record TaskDetail(
            Long id,
            String name,
            Long templateId,
            String templateName,
            String promotionType,
            String promotionText,
            int totalCount,
            int successCount,
            int failCount,
            String status,
            String statusText,
            String createdAt,
            List<ItemRow> items
    ) {
    }
}
