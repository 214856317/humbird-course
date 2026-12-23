package com.humbird.single.pay.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;

/**
 * 模拟网关签名工具：参数按 key 排序拼成 k1=v1&k2=v2...&key=商户密钥，再 MD5。
 * 这是微信支付 v2 的同款思路——排序防参数顺序干扰，密钥防第三方伪造：
 * 签名只有"持有密钥的网关和我们"算得出来，改任何一个参数签名都对不上。
 */
public final class PaySignUtil {

    private PaySignUtil() {
    }

    public static String sign(Map<String, String> params, String merchantKey) {
        Map<String, String> sorted = new TreeMap<>(params);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : sorted.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        sb.append("&key=").append(merchantKey);
        return md5Hex(sb.toString());
    }

    public static boolean verify(Map<String, String> params, String sign, String merchantKey) {
        return sign(params, merchantKey).equalsIgnoreCase(sign);
    }

    private static String md5Hex(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("MD5 摘要计算失败", e);
        }
    }

    /**
     * 课堂演示用：直接对"已拼好的签名原文"计算 sign。
     * 原文格式（与 sign() 的输出一致）：amount=..&orderNo=..&payNo=..&status=1&key=商户密钥
     * 重放攻击演示时用它生成合法 sign，验证"同一签名重放被幂等吸收/篡改参数被验签拦截"。
     */
    public static String signOfPlain(String plain) {
        return md5Hex(plain);
    }

    /** 课堂演示入口：IDE 右键 Run 直接出结果；也可 java -cp ... PaySignUtil "amount=..&orderNo=..&payNo=..&status=1&key=.." */
    public static void main(String[] args) {
        String plain = args.length > 0 ? args[0]
                : "amount=2000&orderNo=HF261218115632117&payNo=PF261218115648127&status=1"
                        + "&key=humbird-course-pay-secret-key-32bytes";
        System.out.println("签名原文: " + plain);
        System.out.println("sign    : " + signOfPlain(plain));
    }
}
