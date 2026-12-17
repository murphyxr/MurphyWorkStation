package com.murphy.workstation.config;

import com.murphy.workstation.entity.InviteCode;
import com.murphy.workstation.entity.User;
import com.murphy.workstation.mapper.InviteCodeMapper;
import com.murphy.workstation.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.SecureRandom;

/**
 * 首次启动时创建内置管理员账号。
 */
@Configuration
public class DataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    /** 邀请码表为空时自动生成的初始邀请码（随机生成，不写死字面量） */
    private static final String INVITE_CODE_PREFIX = "MWS-";
    private static final String INVITE_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int INVITE_CODE_LENGTH = 8;
    private static final int DEMO_INVITE_MAX_USES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Bean
    public ApplicationRunner initAdmin(UserMapper userMapper,
                                       PasswordEncoder passwordEncoder,
                                       @Value("${app.admin.username}") String adminUsername,
                                       @Value("${app.admin.password}") String adminPassword) {
        return args -> {
            try {
                Long existing = userMapper.selectCount(null);
                if (existing != null && existing > 0) {
                    log.info("用户表已有数据，跳过初始化管理员");
                    return;
                }
                User admin = new User();
                admin.setUsername(adminUsername);
                admin.setPassword(passwordEncoder.encode(adminPassword));
                admin.setNickname("工作站管理员");
                admin.setEmail("murphy@example.com");
                admin.setRole("ADMIN");
                admin.setStatus(1);
                userMapper.insert(admin);
                log.info("已创建内置管理员账号: {}", adminUsername);
            } catch (Exception e) {
                // 初始化失败不应导致进程退出，否则会陷入重启循环
                log.error("管理员账号初始化跳过: {}", e.getMessage());
            }
        };
    }

    /**
     * 邀请码表为空时创建演示邀请码，保证注册流程开箱可用。
     */
    @Bean
    public ApplicationRunner initDemoInviteCode(InviteCodeMapper inviteCodeMapper) {
        return args -> {
            try {
                Long existing = inviteCodeMapper.selectCount(null);
                if (existing != null && existing > 0) {
                    log.info("邀请码表已有数据，跳过初始化演示邀请码");
                    return;
                }
                InviteCode demo = new InviteCode();
                String code = generateInviteCode();
                demo.setCode(code);
                demo.setMaxUses(DEMO_INVITE_MAX_USES);
                demo.setUsedCount(0);
                demo.setExpireAt(null);
                demo.setStatus(1);
                demo.setRemark("演示邀请码，邀请码表为空时自动创建");
                inviteCodeMapper.insert(demo);
                log.info("已创建初始邀请码: {}（可用 {} 次，长期有效）",
                        code, DEMO_INVITE_MAX_USES);
            } catch (Exception e) {
                // 初始化失败不应导致进程退出，否则会陷入重启循环
                log.error("演示邀请码初始化跳过: {}", e.getMessage());
            }
        };
    }

    private static String generateInviteCode() {
        StringBuilder sb = new StringBuilder(INVITE_CODE_PREFIX);
        for (int i = 0; i < INVITE_CODE_LENGTH; i++) {
            sb.append(INVITE_CODE_CHARS.charAt(RANDOM.nextInt(INVITE_CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
