package com.murphy.workstation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.RegisterRequest;
import com.murphy.workstation.entity.InviteCode;
import com.murphy.workstation.entity.User;
import com.murphy.workstation.mapper.InviteCodeMapper;
import com.murphy.workstation.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * 注册（FR-REG-002 / FR-REG-003 / FR-REG-005）。
 */
@Service
public class RegisterService {

    private static final Logger log = LoggerFactory.getLogger(RegisterService.class);

    private static final int USERNAME_MIN = 3;
    private static final int USERNAME_MAX = 50;
    private static final int PASSWORD_MIN = 6;
    private static final int INVITE_CODE_MAX = 64;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+$");

    private final UserMapper userMapper;
    private final InviteCodeMapper inviteCodeMapper;
    private final PasswordEncoder passwordEncoder;

    public RegisterService(UserMapper userMapper,
                           InviteCodeMapper inviteCodeMapper,
                           PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.inviteCodeMapper = inviteCodeMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 注册新用户：用户创建与邀请码计数在同一事务内完成。
     */
    @Transactional(rollbackFor = Exception.class)
    public User register(RegisterRequest req) {
        if (req == null) {
            throw validation("注册信息不能为空");
        }

        String username = trim(req.getUsername());
        String email = trim(req.getEmail());
        String inviteCodeValue = trim(req.getInviteCode());
        String password = req.getPassword() == null ? "" : req.getPassword();

        // ---- 字段校验（FR-REG-002） ----
        if (isEmpty(username)) {
            throw validation("请输入用户名");
        }
        if (username.length() < USERNAME_MIN || username.length() > USERNAME_MAX) {
            throw validation("用户名长度需为 3-50 个字符");
        }
        if (isEmpty(password)) {
            throw validation("请输入密码");
        }
        if (password.length() < PASSWORD_MIN) {
            throw validation("密码长度不能少于 6 位");
        }
        if (!isEmpty(email)) {
            if (email.length() > 100) {
                // sys_user.email 为 VARCHAR(100)，先校验避免落到数据库异常
                throw validation("邮箱长度不能超过 100 个字符");
            }
            if (!EMAIL_PATTERN.matcher(email).matches()) {
                throw validation("邮箱格式不正确");
            }
        }
        if (isEmpty(inviteCodeValue)) {
            throw validation("请输入邀请码");
        }
        if (inviteCodeValue.length() > INVITE_CODE_MAX) {
            throw validation("邀请码长度不能超过 64 个字符");
        }

        // ---- 用户名唯一 ----
        if (existsByUsername(username)) {
            throw new BizException(400, "用户名已存在", ErrorCode.USERNAME_EXISTS);
        }

        // ---- 邀请码校验：存在 → 未禁用 → 未过期 → 未达上限 ----
        InviteCode inviteCode = inviteCodeMapper.selectOne(
                Wrappers.<InviteCode>lambdaQuery().eq(InviteCode::getCode, inviteCodeValue));
        assertInviteUsable(inviteCode);

        // 原子消费：校验与自增合并为一条 UPDATE，避免并发超发
        int consumed = inviteCodeMapper.consumeOne(inviteCode.getId());
        if (consumed != 1) {
            // 并发竞争失败，重新读取以给出精确原因
            assertInviteUsable(inviteCodeMapper.selectById(inviteCode.getId()));
            throw new BizException(400, "邀请码使用次数已达上限", ErrorCode.INVITE_EXHAUSTED);
        }

        // ---- 创建用户（默认角色 USER，status=1） ----
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(username);
        user.setEmail(isEmpty(email) ? null : email);
        user.setRole("USER");
        user.setStatus(1);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发注册同名账号：事务回滚，邀请码计数一并回滚
            throw new BizException(400, "用户名已存在", ErrorCode.USERNAME_EXISTS);
        }

        log.info("注册成功: id={}, username={}", user.getId(), username);
        return user;
    }

    /**
     * 按契约顺序校验邀请码可用性。
     */
    private void assertInviteUsable(InviteCode inviteCode) {
        if (inviteCode == null) {
            throw new BizException(400, "邀请码无效", ErrorCode.INVITE_INVALID);
        }
        if (inviteCode.getStatus() == null || inviteCode.getStatus() != 1) {
            throw new BizException(400, "邀请码无效", ErrorCode.INVITE_INVALID);
        }
        LocalDateTime expireAt = inviteCode.getExpireAt();
        if (expireAt != null && !expireAt.isAfter(LocalDateTime.now())) {
            throw new BizException(400, "邀请码已过期", ErrorCode.INVITE_EXPIRED);
        }
        int maxUses = inviteCode.getMaxUses() == null ? 0 : inviteCode.getMaxUses();
        int usedCount = inviteCode.getUsedCount() == null ? 0 : inviteCode.getUsedCount();
        if (usedCount >= maxUses) {
            throw new BizException(400, "邀请码使用次数已达上限", ErrorCode.INVITE_EXHAUSTED);
        }
    }

    private boolean existsByUsername(String username) {
        Long count = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        return count != null && count > 0;
    }

    private static BizException validation(String message) {
        return new BizException(400, message, ErrorCode.VALIDATION_ERROR);
    }

    private static boolean isEmpty(String value) {
        return value == null || value.isEmpty();
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
