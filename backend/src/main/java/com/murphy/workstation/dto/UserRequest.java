package com.murphy.workstation.dto;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class UserRequest {

    @NotBlank(message = "不能为空")
    @Size(min = 3, max = 50, message = "长度需在 3-50 之间")
    private String username;

    /** 新建必填，修改留空表示不改密码 */
    @Size(min = 6, max = 32, message = "长度需在 6-32 之间")
    private String password;

    @Size(max = 50, message = "最长 50 字符")
    private String nickname;

    @Email(message = "格式不正确")
    private String email;

    private String role;

    private Integer status;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}
