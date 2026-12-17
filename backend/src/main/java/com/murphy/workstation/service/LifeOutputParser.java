package com.murphy.workstation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 模型输出解析与校验（MWS-SPEC-003 §5.6 / FR-LIFE-032 / FR-LIFE-036）。
 *
 * <p>解析：从可能带 Markdown 围栏或前后文字的响应中提取第一个合法 JSON 对象。
 * 主推演校验：risk、choices 数量/option key 顺序、字段齐全与长度上限、gains=3、costs 2–3、
 * timeline 节点与 when 与给定时间线节点一致、citations 0–3 且只能引用本次提供的来源。</p>
 */
public final class LifeOutputParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static final String RISK_OK = "ok";
    public static final String RISK_CRISIS = "crisis";

    private LifeOutputParser() {
    }

    // ------------------------------------------------------------ JSON 提取

    /**
     * 去掉前后文字/代码围栏，返回第一个能解析为 JSON 对象的片段；找不到返回 null。
     */
    public static JsonNode extractJsonObject(String content) {
        if (content == null || content.trim().isEmpty()) {
            return null;
        }
        String text = content;
        int searchFrom = 0;
        while (searchFrom < text.length()) {
            int start = text.indexOf('{', searchFrom);
            if (start < 0) {
                return null;
            }
            int end = matchingBrace(text, start);
            if (end < 0) {
                return null;
            }
            try {
                JsonNode node = MAPPER.readTree(text.substring(start, end + 1));
                if (node != null && node.isObject()) {
                    return node;
                }
            } catch (Exception ignored) {
                // 尝试下一个 '{'
            }
            searchFrom = start + 1;
        }
        return null;
    }

    private static int matchingBrace(String text, int start) {
        int depth = 0;
        boolean inString = false;
        boolean escape = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                if (escape) {
                    escape = false;
                } else if (c == '\\') {
                    escape = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    // ------------------------------------------------------------ 场景分析

    /**
     * 解析 {@code {"horizon":{"value":10,"unit":"MINUTE"},"reason":"…"}}。
     *
     * @return 合法结果；结构/取值不合法返回 null
     */
    public static HorizonResult parseHorizon(JsonNode root) {
        if (root == null) {
            return null;
        }
        JsonNode horizon = root.get("horizon");
        if (horizon == null || !horizon.isObject()) {
            return null;
        }
        Integer value = intValue(horizon.get("value"));
        if (value == null) {
            return null;
        }
        JsonNode unitNode = horizon.get("unit");
        if (unitNode == null || !unitNode.isTextual()) {
            return null;
        }
        String unit = LifeSupport.normalizeUnit(unitNode.asText());
        if (!LifeSupport.isValidHorizon(value, unit)) {
            return null;
        }
        String reason = text(root.get("reason"));
        if (reason == null || reason.isEmpty()) {
            reason = "根据选项的差异，选择了这个推演窗口。";
        }
        if (reason.length() > 40) {
            reason = reason.substring(0, 40);
        }
        return new HorizonResult(value, unit, reason);
    }

    // ------------------------------------------------------------ 检索规划

    /**
     * 解析 {@code {"queries":["…"]}} 的原始字符串列表；结构不合法返回 null。
     */
    public static List<String> parseQueries(JsonNode root) {
        if (root == null) {
            return null;
        }
        JsonNode array = root.get("queries");
        if (array == null || !array.isArray()) {
            return null;
        }
        List<String> out = new ArrayList<>();
        for (JsonNode item : array) {
            if (item != null && item.isTextual()) {
                out.add(item.asText());
            }
        }
        return out;
    }

    // ------------------------------------------------------------ 主推演

    /**
     * 校验主推演输出。
     *
     * @param sourceIds 本次检索来源编号集合（无检索时为空集合）
     */
    public static ExploreValidation validateExplore(JsonNode root, List<String> options,
                                                    List<String> timePoints, Set<String> sourceIds) {
        ExploreValidation result = new ExploreValidation();
        List<String> errors = new ArrayList<>();
        if (root == null) {
            result.ok = false;
            result.error = "输出不是合法的 JSON 对象";
            return result;
        }
        JsonNode riskNode = root.get("risk");
        String risk = riskNode != null && riskNode.isTextual() ? riskNode.asText().trim() : null;
        if (risk == null) {
            result.ok = false;
            result.error = "risk 字段缺失";
            return result;
        }
        if (RISK_CRISIS.equals(risk)) {
            String message = text(root.get("message"));
            if (message == null || message.isEmpty()) {
                result.ok = false;
                result.error = "risk=crisis 时必须提供非空的 message";
                return result;
            }
            result.ok = true;
            result.crisis = true;
            result.crisisMessage = message;
            return result;
        }
        if (!RISK_OK.equals(risk)) {
            result.ok = false;
            result.error = "risk 必须为 \"ok\" 或 \"crisis\"";
            return result;
        }
        JsonNode choicesNode = root.get("choices");
        if (choicesNode == null || !choicesNode.isArray()) {
            result.ok = false;
            result.error = "choices 必须为数组";
            return result;
        }
        if (choicesNode.size() != options.size()) {
            result.ok = false;
            result.error = "choices 数量必须为 " + options.size() + "（与选项数量一致）";
            return result;
        }

        Set<String> safeSources = sourceIds == null ? new LinkedHashSet<String>() : sourceIds;
        ArrayNode outChoices = MAPPER.createArrayNode();
        for (int i = 0; i < options.size(); i++) {
            errors.clear();
            JsonNode choice = choicesNode.get(i);
            String prefix = "choices[" + i + "]";
            if (choice == null || !choice.isObject()) {
                result.ok = false;
                result.error = prefix + " 必须为对象";
                return result;
            }
            String expectedKey = LifeSupport.optionKey(i);
            String option = text(choice.get("option"));
            if (option == null || !expectedKey.equalsIgnoreCase(option.trim())) {
                result.ok = false;
                result.error = prefix + ".option 必须为 " + expectedKey;
                return result;
            }
            String name = required(choice.get("name"), 8, prefix + ".name", errors);
            String tagline = required(choice.get("tagline"), 30, prefix + ".tagline", errors);

            // timeline
            ArrayNode outTimeline = MAPPER.createArrayNode();
            JsonNode timelineNode = choice.get("timeline");
            if (timelineNode == null || !timelineNode.isArray()) {
                errors.add(prefix + ".timeline 必须为数组");
            } else if (timelineNode.size() != timePoints.size()) {
                errors.add(prefix + ".timeline 必须恰好包含 " + timePoints.size() + " 个节点");
            } else {
                for (int j = 0; j < timePoints.size(); j++) {
                    JsonNode point = timelineNode.get(j);
                    if (point == null || !point.isObject()) {
                        errors.add(prefix + ".timeline[" + j + "] 必须为对象");
                        continue;
                    }
                    String when = text(point.get("when"));
                    if (when == null || !sameNode(when, timePoints.get(j))) {
                        errors.add(prefix + ".timeline[" + j + "].when 必须为「" + timePoints.get(j) + "」");
                    }
                    String what = required(point.get("what"), 40, prefix + ".timeline[" + j + "].what", errors);
                    if (when != null && what != null) {
                        ObjectNode node = outTimeline.addObject();
                        node.put("when", timePoints.get(j));
                        node.put("what", what);
                    }
                }
            }

            List<String> gains = stringArray(choice.get("gains"), 3, 3, prefix + ".gains", errors);
            List<String> costs = stringArray(choice.get("costs"), 2, 3, prefix + ".costs", errors);
            String uncertainty = required(choice.get("uncertainty"), 40, prefix + ".uncertainty", errors);
            String suitsIf = required(choice.get("suitsIf"), 40, prefix + ".suitsIf", errors);
            String experiment = required(choice.get("experiment"), 40, prefix + ".experiment", errors);

            // citations：0–3 个、去重、只能来自本次提供的来源
            List<String> citations = new ArrayList<>();
            JsonNode citationsNode = choice.get("citations");
            if (citationsNode == null || !citationsNode.isArray()) {
                errors.add(prefix + ".citations 必须为数组");
            } else if (citationsNode.size() > 3) {
                errors.add(prefix + ".citations 最多 3 个");
            } else {
                for (JsonNode citation : citationsNode) {
                    if (citation == null || !citation.isTextual()) {
                        errors.add(prefix + ".citations 元素必须为字符串");
                        continue;
                    }
                    String id = citation.asText().trim();
                    if (!safeSources.contains(id)) {
                        errors.add(prefix + ".citations 只能引用本次提供的来源编号");
                    } else if (!citations.contains(id)) {
                        citations.add(id);
                    }
                }
            }

            if (!errors.isEmpty()) {
                result.ok = false;
                result.error = errors.get(0);
                return result;
            }

            ObjectNode out = outChoices.addObject();
            out.put("option", expectedKey);
            out.put("name", name);
            out.put("tagline", tagline);
            out.set("timeline", outTimeline);
            ArrayNode gainsArray = out.putArray("gains");
            for (String gain : gains) {
                gainsArray.add(gain);
            }
            ArrayNode costsArray = out.putArray("costs");
            for (String cost : costs) {
                costsArray.add(cost);
            }
            out.put("uncertainty", uncertainty);
            out.put("suitsIf", suitsIf);
            out.put("experiment", experiment);
            ArrayNode citationsArray = out.putArray("citations");
            for (String citation : citations) {
                citationsArray.add(citation);
            }
        }

        ObjectNode normalized = MAPPER.createObjectNode();
        normalized.put("risk", RISK_OK);
        normalized.set("choices", outChoices);
        result.ok = true;
        result.normalized = normalized;
        return result;
    }

    /** 构造一个校验失败结果（如模型输出根本没有可解析的 JSON）。 */
    public static ExploreValidation invalid(String error) {
        ExploreValidation result = new ExploreValidation();
        result.ok = false;
        result.error = error;
        return result;
    }

    private static String required(JsonNode node, int maxLength, String fieldPath, List<String> errors) {
        String value = text(node);
        if (value == null || value.isEmpty()) {
            errors.add(fieldPath + " 不能为空");
            return null;
        }
        if (value.length() > maxLength) {
            errors.add(fieldPath + " 不能超过 " + maxLength + " 字");
            return null;
        }
        return value;
    }

    private static List<String> stringArray(JsonNode node, int minSize, int maxSize,
                                            String fieldPath, List<String> errors) {
        List<String> out = new ArrayList<>();
        if (node == null || !node.isArray()) {
            errors.add(fieldPath + " 必须为数组");
            return out;
        }
        if (node.size() < minSize || node.size() > maxSize) {
            errors.add(fieldPath + " 数量必须为 " + minSize + (minSize == maxSize ? ""
                    : "–" + maxSize) + " 条");
            return out;
        }
        for (int i = 0; i < node.size(); i++) {
            String value = text(node.get(i));
            if (value == null || value.isEmpty()) {
                errors.add(fieldPath + "[" + i + "] 不能为空");
            } else if (value.length() > 24) {
                errors.add(fieldPath + "[" + i + "] 不能超过 24 字");
            } else {
                out.add(value);
            }
        }
        return out;
    }

    /** 时间线节点比较：忽略空白差异后必须完全一致。 */
    private static boolean sameNode(String when, String expected) {
        return stripWhitespace(when).equals(stripWhitespace(expected));
    }

    private static String stripWhitespace(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("\\s+", "");
    }

    private static String text(JsonNode node) {
        if (node == null || node.isNull() || !node.isTextual()) {
            return null;
        }
        return node.asText().trim();
    }

    private static Integer intValue(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isIntegralNumber()) {
            long value = node.asLong();
            if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                return null;
            }
            return (int) value;
        }
        if (node.isNumber()) {
            double value = node.asDouble();
            if (value != Math.rint(value) || Double.isNaN(value)
                    || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                return null;
            }
            return (int) value;
        }
        if (node.isTextual()) {
            try {
                return Integer.parseInt(node.asText().trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    public static String lower(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    /** 场景分析解析结果。 */
    public static final class HorizonResult {
        private final int value;
        private final String unit;
        private final String reason;

        public HorizonResult(int value, String unit, String reason) {
            this.value = value;
            this.unit = unit;
            this.reason = reason;
        }

        public int getValue() {
            return value;
        }

        public String getUnit() {
            return unit;
        }

        public String getReason() {
            return reason;
        }
    }

    /** 主推演校验结果。 */
    public static final class ExploreValidation {
        private boolean ok;
        private String error;
        private boolean crisis;
        private String crisisMessage;
        private JsonNode normalized;

        public boolean isOk() {
            return ok;
        }

        public String getError() {
            return error;
        }

        public boolean isCrisis() {
            return crisis;
        }

        public String getCrisisMessage() {
            return crisisMessage;
        }

        public JsonNode getNormalized() {
            return normalized;
        }
    }
}
