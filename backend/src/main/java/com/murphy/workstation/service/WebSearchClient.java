package com.murphy.workstation.service;

import java.util.List;

/**
 * 联网检索客户端抽象（FR-LLM-008 / NFR-MAINT-002）。
 *
 * <p>当前实现为 DeepSeek 官方 Search API（{@link DeepSeekWebSearchClient}）：
 * 复用管理端已配置的 DeepSeek provider 的 API Key，无需额外检索凭据，
 * 也不存在检索配置表或管理接口。</p>
 *
 * <p>可用性必须在每次检索开始时<b>动态判断</b>（取决于运行时是否存在已启用且可解密的
 * DeepSeek provider），不得在构造时固定。</p>
 */
public interface WebSearchClient {

    /** 运行时是否可用于检索（每次检索开始时调用）。 */
    boolean isConfigured();

    /**
     * 执行一次搜索。
     *
     * @param query         搜索词（已由调用方去除身份信息，且不含补充材料原文）
     * @param maxResults    本次需要条数
     * @param timeoutMillis 本次调用可用的总时间预算（单次仍受 20s 上限约束）
     * @param oriQuestion   用户原始问题（可选，透传给检索服务用于相关性；可为 null）
     * @return 命中结果；失败返回 {@code null}（调用方按检索失败处理）
     */
    List<SearchHit> search(String query, int maxResults, long timeoutMillis, String oriQuestion);

    /** 单条搜索结果；正文仅截取片段，不抓取完整网页。 */
    final class SearchHit {
        private final String title;
        private final String url;
        private final String content;
        private final String publishedDate;
        private final String siteName;

        public SearchHit(String title, String url, String content, String publishedDate) {
            this(title, url, content, publishedDate, null);
        }

        public SearchHit(String title, String url, String content, String publishedDate, String siteName) {
            this.title = title;
            this.url = url;
            this.content = content;
            this.publishedDate = publishedDate;
            this.siteName = siteName;
        }

        public String getTitle() {
            return title;
        }

        public String getUrl() {
            return url;
        }

        public String getContent() {
            return content;
        }

        public String getPublishedDate() {
            return publishedDate;
        }

        /** 来源站点名（如 "site_name"）；可为 null，由调用方回退到 URL 主机名。 */
        public String getSiteName() {
            return siteName;
        }
    }
}
