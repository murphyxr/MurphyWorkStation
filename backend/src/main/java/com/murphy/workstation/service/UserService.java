package com.murphy.workstation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.PageResult;
import com.murphy.workstation.dto.UserRequest;
import com.murphy.workstation.dto.UserView;
import com.murphy.workstation.entity.User;
import com.murphy.workstation.mapper.UserMapper;
import com.murphy.workstation.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public UserService(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public Map<String, Object> login(String username, String password) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
            throw new BizException(401, "用户名或密码错误", ErrorCode.UNAUTHORIZED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(403, "该账号已被禁用，请联系管理员", ErrorCode.FORBIDDEN);
        }

        String token = jwtUtil.generate(user.getId(), user.getUsername(), user.getRole());
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", UserView.from(user));
        return result;
    }

    public UserView getById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        return UserView.from(user);
    }

    public PageResult<UserView> page(int pageNo, int size, String keyword) {
        long current = Math.max(pageNo, 1);
        long pageSize = Math.min(Math.max(size, 1), 100);

        LambdaQueryWrapper<User> wrapper = Wrappers.lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw).or().like(User::getNickname, kw));
        }
        wrapper.orderByDesc(User::getId);

        Page<User> result = userMapper.selectPage(new Page<>(current, pageSize), wrapper);
        List<UserView> records = result.getRecords().stream()
                .map(UserView::from)
                .collect(Collectors.toList());
        return new PageResult<>(records, result.getTotal(), (int) current, (int) pageSize);
    }

    @Transactional
    public UserView create(UserRequest req) {
        if (!StringUtils.hasText(req.getPassword())) {
            throw new BizException(400, "新建用户必须设置密码");
        }
        if (existsByUsername(req.getUsername())) {
            throw new BizException(400, "用户名已存在");
        }

        User user = new User();
        user.setUsername(req.getUsername().trim());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setNickname(StringUtils.hasText(req.getNickname()) ? req.getNickname() : req.getUsername());
        user.setEmail(req.getEmail());
        user.setRole(StringUtils.hasText(req.getRole()) ? req.getRole() : "USER");
        user.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        userMapper.insert(user);
        return UserView.from(user);
    }

    @Transactional
    public UserView update(Long id, UserRequest req) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }

        if (StringUtils.hasText(req.getUsername()) && !req.getUsername().equals(user.getUsername())) {
            if (existsByUsername(req.getUsername())) {
                throw new BizException(400, "用户名已存在");
            }
            user.setUsername(req.getUsername().trim());
        }
        if (StringUtils.hasText(req.getPassword())) {
            user.setPassword(passwordEncoder.encode(req.getPassword()));
        }
        if (req.getNickname() != null) {
            user.setNickname(req.getNickname());
        }
        if (req.getEmail() != null) {
            user.setEmail(req.getEmail());
        }
        if (StringUtils.hasText(req.getRole())) {
            user.setRole(req.getRole());
        }
        if (req.getStatus() != null) {
            user.setStatus(req.getStatus());
        }
        // strictUpdateFill 只填 null 字段，而这里是从库里查出来的旧实体，必须显式覆盖
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return UserView.from(user);
    }

    @Transactional
    public void delete(Long id, Long currentUserId) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        if (user.getId().equals(currentUserId)) {
            throw new BizException(400, "不能删除当前登录账号");
        }
        if ("admin".equals(user.getUsername())) {
            throw new BizException(400, "内置管理员账号不可删除");
        }
        userMapper.deleteById(id);
    }

    private boolean existsByUsername(String username) {
        Long count = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, username.trim()));
        return count != null && count > 0;
    }
}
