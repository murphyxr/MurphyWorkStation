package com.murphy.workstation.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 版本化提示词（MWS-SPEC-003 §5 / FR-LIFE-035）。
 *
 * <p>三个版本：{@code life-horizon-v1}（场景分析）、{@code life-research-v1}（检索规划）、
 * {@code life-explore-v1}（主推演），以 UTF-8 资源文件存放于 {@code classpath:prompts/}。
 * 每个文件包含 {@code [SYSTEM]} 与 {@code [USER]} 两段，占位符为 {@code {{NAME}}}。</p>
 */
@Service
public class PromptService {

    public static final String VERSION_HORIZON = "life-horizon-v1";
    public static final String VERSION_RESEARCH = "life-research-v1";
    public static final String VERSION_EXPLORE = "life-explore-v1";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([A-Z_]+)\\}\\}");
    private static final String SYSTEM_MARK = "[SYSTEM]";
    private static final String USER_MARK = "[USER]";

    private final Map<String, PromptPair> templates = new ConcurrentHashMap<>();

    public String system(String version) {
        return template(version).system;
    }

    public String buildHorizonUser(String problem, String background, String focus, List<String> options) {
        Map<String, String> values = new HashMap<>();
        values.put("PROBLEM", problem);
        values.put("BACKGROUND", background == null ? "无" : background);
        values.put("FOCUS", focus);
        values.put("OPTIONS", optionsBlock(options));
        return render(template(VERSION_HORIZON).user, values);
    }

    public String buildResearchSystem(String currentYear) {
        Map<String, String> values = new HashMap<>();
        values.put("CURRENT_YEAR", currentYear);
        return render(template(VERSION_RESEARCH).system, values);
    }

    public String buildResearchUser(String problem, String background, String focus,
                                    List<String> options, String horizonText, String currentDate) {
        Map<String, String> values = new HashMap<>();
        values.put("PROBLEM", problem);
        values.put("BACKGROUND", background == null ? "无" : background);
        values.put("FOCUS", focus);
        values.put("OPTIONS", optionsBlock(options));
        values.put("HORIZON", horizonText);
        values.put("CURRENT_DATE", currentDate);
        return render(template(VERSION_RESEARCH).user, values);
    }

    public String buildExploreUser(String problem, String background, String focus,
                                   String horizonText, List<String> timePoints,
                                   List<String> options, String evidenceBlock,
                                   String researchBlock) {
        Map<String, String> values = new HashMap<>();
        values.put("PROBLEM", problem);
        values.put("BACKGROUND", background == null ? "无" : background);
        values.put("FOCUS", focus);
        values.put("HORIZON", horizonText);
        String timePointText = "";
        if (timePoints != null) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < timePoints.size(); i++) {
                if (i > 0) {
                    sb.append(" / ");
                }
                sb.append(timePoints.get(i));
            }
            timePointText = sb.toString();
        }
        values.put("TIME_POINTS", timePointText);
        values.put("OPTIONS", optionsBlock(options));
        values.put("EVIDENCE_BLOCK", evidenceBlock == null ? "" : evidenceBlock);
        values.put("RESEARCH_BLOCK", researchBlock == null ? "" : researchBlock);
        return render(template(VERSION_EXPLORE).user, values);
    }

    private static String optionsBlock(List<String> options) {
        StringBuilder sb = new StringBuilder();
        if (options == null) {
            return "";
        }
        for (int i = 0; i < options.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(LifeSupport.optionKey(i)).append(". ").append(options.get(i));
        }
        return sb.toString();
    }

    private PromptPair template(String version) {
        PromptPair existing = templates.get(version);
        if (existing != null) {
            return existing;
        }
        PromptPair loaded = load(version);
        templates.put(version, loaded);
        return loaded;
    }

    private static PromptPair load(String version) {
        ClassPathResource resource = new ClassPathResource("prompts/" + version + ".txt");
        String raw;
        try (InputStream in = resource.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            raw = new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("缺少提示词资源: " + version, e);
        }
        int systemIndex = raw.indexOf(SYSTEM_MARK);
        int userIndex = raw.indexOf(USER_MARK);
        if (systemIndex < 0 || userIndex < 0 || userIndex < systemIndex) {
            throw new IllegalStateException("提示词资源格式不正确: " + version);
        }
        String system = raw.substring(systemIndex + SYSTEM_MARK.length(), userIndex).trim();
        String user = raw.substring(userIndex + USER_MARK.length()).trim();
        return new PromptPair(system, user);
    }

    /** 单次扫描替换占位符，避免用户输入内容被二次当占位符展开。 */
    private static String render(String template, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value == null ? "" : value));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static final class PromptPair {
        private final String system;
        private final String user;

        private PromptPair(String system, String user) {
            this.system = system;
            this.user = user;
        }
    }
}
