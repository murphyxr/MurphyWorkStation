package com.murphy.workstation.service;

import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 平行人生（MWS-SPEC-003）的输入校验、枚举与推演窗口 / 时间线节点（§5.5）。
 */
public final class LifeSupport {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_SUCCEEDED = "SUCCEEDED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_BLOCKED = "BLOCKED";

    public static final String UNIT_MINUTE = "MINUTE";
    public static final String UNIT_HOUR = "HOUR";
    public static final String UNIT_DAY = "DAY";
    public static final String UNIT_WEEK = "WEEK";
    public static final String UNIT_MONTH = "MONTH";
    public static final String UNIT_YEAR = "YEAR";

    public static final int PROBLEM_MIN = 10;
    public static final int PROBLEM_MAX = 500;
    public static final int BACKGROUND_MAX = 200;
    public static final int OPTION_MIN = 2;
    public static final int OPTION_MAX = 4;
    public static final int OPTION_TEXT_MAX = 90;

    /** 30 年换算为分钟：30 * 365 * 24 * 60（1 月按 30 天、1 年按 365 天） */
    private static final long MAX_TOTAL_MINUTES = 30L * 365L * 24L * 60L;
    private static final long MINUTES_PER_HOUR = 60L;
    private static final long MINUTES_PER_DAY = 24L * 60L;
    private static final long MINUTES_PER_WEEK = 7L * MINUTES_PER_DAY;
    private static final long MINUTES_PER_MONTH = 30L * MINUTES_PER_DAY;
    private static final long MINUTES_PER_YEAR = 365L * MINUTES_PER_DAY;

    private static final Set<String> FOCUS_VALUES = new HashSet<>(Arrays.asList(
            "事业", "学业", "关系", "生活", "财务", "健康", "其他"));

    private static final Map<String, Integer> UNIT_MINUTES = new LinkedHashMap<>();

    static {
        UNIT_MINUTES.put(UNIT_MINUTE, 1);
        UNIT_MINUTES.put(UNIT_HOUR, 60);
        UNIT_MINUTES.put(UNIT_DAY, 1440);
        UNIT_MINUTES.put(UNIT_WEEK, 10080);
        UNIT_MINUTES.put(UNIT_MONTH, 43200);
        UNIT_MINUTES.put(UNIT_YEAR, 525600);
    }

    private LifeSupport() {
    }

    // ------------------------------------------------------------ 校验

    public static String normalizeProblem(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw validation("先写下你的问题");
        }
        String value = raw.trim();
        if (value.length() < PROBLEM_MIN || value.length() > PROBLEM_MAX) {
            throw validation("问题长度需为 10-500 字");
        }
        return value;
    }

    public static String normalizeBackground(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > BACKGROUND_MAX) {
            throw validation("背景不能超过 200 字");
        }
        return value;
    }

    public static String normalizeFocus(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (!FOCUS_VALUES.contains(value)) {
            throw validation("关注领域无效");
        }
        return value;
    }

    public static List<String> normalizeOptions(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            throw validation("至少写两个选项");
        }
        List<String> cleaned = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String item : raw) {
            String value = item == null ? "" : item.trim();
            if (value.isEmpty()) {
                throw validation("请填写选项内容");
            }
            if (value.length() > OPTION_TEXT_MAX) {
                throw validation("每个选项不能超过 90 个字符");
            }
            if (!seen.add(value)) {
                throw validation("选项内容不能重复");
            }
            cleaned.add(value);
        }
        if (cleaned.size() < OPTION_MIN) {
            throw validation("至少写两个选项");
        }
        if (cleaned.size() > OPTION_MAX) {
            throw validation("最多填写 4 个选项");
        }
        return cleaned;
    }

    public static String normalizeUnit(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    public static boolean isValidUnit(String unit) {
        return unit != null && UNIT_MINUTES.containsKey(unit);
    }

    public static Integer normalizeHorizonValue(Integer raw) {
        if (raw == null) {
            throw validation("推演窗口不合法");
        }
        return raw;
    }

    public static String normalizeHorizonUnit(String raw) {
        String unit = normalizeUnit(raw);
        if (!isValidUnit(unit)) {
            throw validation("推演窗口单位不合法");
        }
        return unit;
    }

    public static void validateHorizon(int value, String unit) {
        if (!isValidHorizon(value, unit)) {
            throw validation("推演窗口需在 1 分钟到 30 年之间");
        }
    }

    /**
     * 推演窗口合法性：正整数 + 六种单位，总时长 1 分钟–30 年。
     */
    public static boolean isValidHorizon(int value, String unit) {
        if (value <= 0 || !isValidUnit(unit)) {
            return false;
        }
        long totalMinutes = (long) value * unitMinutes(unit);
        return totalMinutes >= 1L && totalMinutes <= MAX_TOTAL_MINUTES;
    }

    public static long totalMinutes(int value, String unit) {
        return (long) value * unitMinutes(unit);
    }

    public static int unitMinutes(String unit) {
        Integer minutes = UNIT_MINUTES.get(unit);
        if (minutes == null) {
            throw new IllegalArgumentException("unknown horizon unit: " + unit);
        }
        return minutes;
    }

    public static String unitLabel(String unit) {
        if (UNIT_MINUTE.equals(unit)) {
            return "分钟";
        }
        if (UNIT_HOUR.equals(unit)) {
            return "小时";
        }
        if (UNIT_DAY.equals(unit)) {
            return "天";
        }
        if (UNIT_WEEK.equals(unit)) {
            return "周";
        }
        if (UNIT_MONTH.equals(unit)) {
            return "个月";
        }
        if (UNIT_YEAR.equals(unit)) {
            return "年";
        }
        return "";
    }

    public static String horizonText(int value, String unit) {
        return value + " " + unitLabel(unit);
    }

    public static String optionKey(int index) {
        return String.valueOf((char) ('A' + index));
    }

    // ------------------------------------------------- 时间线节点（§5.5）

    /**
     * 按推演窗口生成 3–4 个自然刻度的时间线节点，严格递增且末节点为窗口末点。
     *
     * <p>规格 §5.5 验收基线（5 分钟 → 1/3/5 分钟；10 分钟 → 2/5/10 分钟；2 小时 → 30 分钟/1 小时/2 小时；
     * 3 天 → 1/2/3 天；6 个月 → 1/3/6 个月；1 年 → 1 个月/3 个月/1 年；5 年 → 3 个月/1 年/3 年/5 年）
     * 由下面的分段规则自然得出；分钟级极小窗口使用秒级节点以保证 3 个严格递增节点。</p>
     */
    public static List<String> timeline(int value, String unit) {
        long end = totalMinutes(value, unit);
        List<String> nodes = new ArrayList<>();
        if (end <= 2) {
            if (end == 1) {
                nodes.add("20 秒后");
                nodes.add("40 秒后");
            } else {
                nodes.add("30 秒后");
                nodes.add("1 分钟后");
            }
            nodes.add(endLabel(value, unit));
            return nodes;
        }

        long[] milestones;
        if (end == 3) {
            milestones = new long[]{1, 2};
        } else if (end <= 7) {
            milestones = new long[]{1, 3};
        } else if (end <= 12) {
            milestones = new long[]{2, 5};
        } else if (end <= 20) {
            milestones = new long[]{5, 10};
        } else if (end <= 30) {
            milestones = new long[]{5, 15};
        } else if (end <= 60) {
            milestones = new long[]{10, 30};
        } else if (end <= 120) {
            milestones = new long[]{30, 60};
        } else if (end <= 240) {
            milestones = new long[]{60, 120};
        } else if (end <= 480) {
            milestones = new long[]{60, 240};
        } else if (end <= 1440) {
            milestones = new long[]{360, 720};
        } else if (end <= 2880) {
            milestones = new long[]{720, 1440};
        } else if (end <= 4320) {
            milestones = new long[]{1440, 2880};
        } else if (end <= 10080) {
            milestones = new long[]{1440, 4320};
        } else if (end <= 20160) {
            milestones = new long[]{4320, 10080};
        } else if (end <= 43200) {
            milestones = new long[]{10080, 20160};
        } else if (end <= 86400) {
            milestones = new long[]{21600, 43200};
        } else if (end <= 129600) {
            milestones = new long[]{43200, 86400};
        } else if (end <= 259200) {
            milestones = new long[]{43200, 129600};
        } else if (end <= 525600) {
            milestones = new long[]{43200, 129600};
        } else if (end <= 1576800) {
            milestones = new long[]{129600, 525600};
        } else {
            milestones = new long[]{129600, 525600, 1576800};
        }
        for (long milestone : milestones) {
            if (milestone > 0 && milestone < end) {
                nodes.add(labelForMinutes(milestone));
            }
        }
        nodes.add(endLabel(value, unit));
        return nodes;
    }

    /** 末节点使用用户选择的窗口单位与数值，如「5 分钟后」「1 个月后」。 */
    private static String endLabel(int value, String unit) {
        return value + " " + unitLabel(unit) + "后";
    }

    /** 中间节点按其自身最自然的单位表达（分钟/小时/天/周/月/年）。 */
    private static String labelForMinutes(long minutes) {
        if (minutes % MINUTES_PER_YEAR == 0) {
            return (minutes / MINUTES_PER_YEAR) + " 年后";
        }
        if (minutes % MINUTES_PER_MONTH == 0) {
            return (minutes / MINUTES_PER_MONTH) + " 个月后";
        }
        if (minutes % MINUTES_PER_WEEK == 0) {
            return (minutes / MINUTES_PER_WEEK) + " 周后";
        }
        if (minutes % MINUTES_PER_DAY == 0) {
            return (minutes / MINUTES_PER_DAY) + " 天后";
        }
        if (minutes % MINUTES_PER_HOUR == 0) {
            return (minutes / MINUTES_PER_HOUR) + " 小时后";
        }
        return minutes + " 分钟后";
    }

    private static BizException validation(String message) {
        return new BizException(400, message, ErrorCode.VALIDATION_ERROR);
    }
}
