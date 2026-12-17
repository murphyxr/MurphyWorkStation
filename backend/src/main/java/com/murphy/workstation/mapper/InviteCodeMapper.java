package com.murphy.workstation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.murphy.workstation.entity.InviteCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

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
}
