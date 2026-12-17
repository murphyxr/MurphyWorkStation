package com.murphy.workstation.dto;

/**
 * 注册入参（FR-REG-002）。字段校验在 {@code RegisterService} 内显式完成，
 * 以便按契约返回可直接展示的中文 message 与 errorCode。
 */
public class RegisterRequest {

    private String username;
    private String email;
    private String inviteCode;
    private String password;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getInviteCode() {
        return inviteCode;
    }

    public void setInviteCode(String inviteCode) {
        this.inviteCode = inviteCode;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
