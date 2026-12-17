package com.murphy.workstation.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * 大模型 API Key 的 AES-GCM 加解密（FR-LLM-006 / NFR-SEC-002）。
 *
 * <p>密钥来自 {@code app.llm.encryption-secret}（默认回退到既有 {@code JWT_SECRET}），
 * 经 SHA-256 派生后取前 16 字节作为 AES-128-GCM 密钥（JDK 8 默认策略即支持，不依赖
 * 无限强度 JCE 策略文件），不新增必填环境变量、不写死在代码里。</p>
 *
 * <p>密文格式：{@code v1:} + Base64(12 字节随机 IV ‖ 密文 + 16 字节认证标签)。</p>
 */
@Component
public class LlmKeyCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String VERSION_PREFIX = "v1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final String DERIVE_CONTEXT = "mws-llm-key-v1:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec keySpec;

    public LlmKeyCipher(@Value("${app.llm.encryption-secret}") String secret) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalStateException("缺少 API Key 加密密钥配置（app.llm.encryption-secret）");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] derived = digest.digest((DERIVE_CONTEXT + secret).getBytes(StandardCharsets.UTF_8));
            this.keySpec = new SecretKeySpec(Arrays.copyOf(derived, 16), "AES");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 加密明文 API Key；每次使用随机 IV，同一明文得到不同密文。 */
    public String encrypt(String plainText) {
        if (plainText == null) {
            throw new IllegalArgumentException("明文不能为空");
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return VERSION_PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("API Key 加密失败");
        }
    }

    /** 解密；失败（密钥变更、密文损坏）抛异常，调用方按「无法解密」处理且不得输出密文或密钥。 */
    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(VERSION_PREFIX)) {
            throw new IllegalStateException("密文格式不正确");
        }
        try {
            byte[] combined = Base64.getDecoder().decode(stored.substring(VERSION_PREFIX.length()));
            if (combined.length <= IV_BYTES) {
                throw new IllegalStateException("密文格式不正确");
            }
            byte[] iv = new byte[IV_BYTES];
            System.arraycopy(combined, 0, iv, 0, IV_BYTES);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] plain = cipher.doFinal(combined, IV_BYTES, combined.length - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("API Key 解密失败");
        }
    }

    /** 仅保留末 4 位用于掩码展示；过短的 Key 不保留任何字符。 */
    public static String last4(String plainText) {
        if (plainText == null) {
            return "";
        }
        String trimmed = plainText.trim();
        if (trimmed.length() < 4) {
            return "";
        }
        return trimmed.substring(trimmed.length() - 4);
    }
}
