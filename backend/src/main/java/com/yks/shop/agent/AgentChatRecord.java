package com.yks.shop.agent;

import com.yks.shop.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** 导购页面上能看到的一轮发言。 */
@Getter
@Setter
@Entity
@Table(name = "agent_chat_record")
public class AgentChatRecord extends BaseEntity {

    private Long userId;

    /** user 或 bot */
    @Column(nullable = false, length = 16)
    private String role;

    @Lob
    @Column(nullable = false)
    private String text;

    /** 商品卡片、订单和物流，JSON。买家发言为空。 */
    @Lob
    private String extraJson;
}
