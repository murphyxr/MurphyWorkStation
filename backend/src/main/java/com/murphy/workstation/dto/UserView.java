package com.murphy.workstation.dto;

import com.murphy.workstation.entity.User;

import java.time.LocalDateTime;

/**
 * 对外输出的用户视图（不含密码）。
 */
public class UserView {

    private Long id;
    private String username;
    private String nickname;
    private String email;
    private String role;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static UserView from(User u) {
        UserView v = new UserView();
        v.id = u.getId();
        v.username = u.getUsername();
        v.nickname = u.getNickname();
        v.email = u.getEmail();
        v.role = u.getRole();
        v.status = u.getStatus();
        v.createdAt = u.getCreatedAt();
        v.updatedAt = u.getUpdatedAt();
        return v;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getNickname() {
        return nickname;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public Integer getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
