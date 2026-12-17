package com.murphy.workstation.dto;

/**
 * 邀请码统计（MWS-SPEC-002 §4.3.2）。
 *
 * <p>五类互斥，{@code total = available + exhausted + expired + disabled}；
 * 由数据库单条聚合查询得出，不在内存中遍历全表。</p>
 */
public class InviteCodeStats {

    private long total;

    private long available;

    private long exhausted;

    private long expired;

    private long disabled;

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public long getAvailable() {
        return available;
    }

    public void setAvailable(long available) {
        this.available = available;
    }

    public long getExhausted() {
        return exhausted;
    }

    public void setExhausted(long exhausted) {
        this.exhausted = exhausted;
    }

    public long getExpired() {
        return expired;
    }

    public void setExpired(long expired) {
        this.expired = expired;
    }

    public long getDisabled() {
        return disabled;
    }

    public void setDisabled(long disabled) {
        this.disabled = disabled;
    }
}
