package com.murphy.workstation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.murphy.workstation.dto.InviteCodeStats;
import com.murphy.workstation.entity.InviteCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface InviteCodeMapper extends BaseMapper<InviteCode> {

    /**
     * 原子消费一次邀请码：仅当「可用 + 未过期 + 未达上限」时才自增 used_count。
     *
     * <p>把校验与自增合并成一条 UPDATE，依赖 InnoDB 行锁避免并发超发。</p>
     *
     * @return 1 表示消费成功；0 表示状态已变化（被禁用/过期/已达上限）
     */
    @Update("UPDATE sys_invite_code SET used_count = used_count + 1, updated_at = NOW() "
            + "WHERE id = #{id} AND status = 1 AND used_count < max_uses "
            + "AND (expire_at IS NULL OR expire_at > NOW())")
    int consumeOne(@Param("id") Long id);

    /**
     * 邀请码统计（FR-INV-002 / FR-INV-004）：一条 SQL 聚合，五类互斥。
     *
     * <p>状态优先级与 {@code InviteCodeView.resolveState} 一致：
     * 已禁用（status != 1）&gt; 已过期（expire_at 非空且 &lt;= now）&gt; 已用完（used_count &gt;= max_uses）&gt; 可用。
     * 满足「五类之和 = total」。{@code now} 由调用方传入，与列表/注册校验使用同一个时间基准。</p>
     */
    @Select("SELECT COUNT(*) AS `total`, "
            + "COALESCE(SUM(CASE WHEN status IS NULL OR status <> 1 THEN 1 ELSE 0 END), 0) AS `disabled`, "
            + "COALESCE(SUM(CASE WHEN status = 1 AND expire_at IS NOT NULL AND expire_at <= #{now} "
            + "THEN 1 ELSE 0 END), 0) AS `expired`, "
            + "COALESCE(SUM(CASE WHEN status = 1 AND (expire_at IS NULL OR expire_at > #{now}) "
            + "AND used_count >= max_uses THEN 1 ELSE 0 END), 0) AS `exhausted`, "
            + "COALESCE(SUM(CASE WHEN status = 1 AND (expire_at IS NULL OR expire_at > #{now}) "
            + "AND used_count < max_uses THEN 1 ELSE 0 END), 0) AS `available` "
            + "FROM sys_invite_code")
    InviteCodeStats stats(@Param("now") LocalDateTime now);
}
