package com.nextai.camera.ui.share;

import java.util.HashSet;
import java.util.Set;

/**
 * Pure JVM unit test verifying MessagingAppCatalog's 60-app messaging catalog
 * integrity (no duplicates, core messaging packages present) and 5% corner ratio constant.
 */
public final class MessagingShareHelperTest {

    public static void main(String[] args) {
        MessagingAppCatalog.Spec[] catalog = MessagingAppCatalog.all();
        assertTrue(catalog.length >= 55, "Catalog must contain at least 55 messaging apps, found " + catalog.length);

        Set<String> seen = new HashSet<String>();
        for (MessagingAppCatalog.Spec spec : catalog) {
            assertTrue(spec.packageName != null && !spec.packageName.trim().isEmpty(), "Package name must be non-empty");
            assertTrue(spec.defaultLabel != null && !spec.defaultLabel.trim().isEmpty(), "Label must be non-empty");
            assertTrue(seen.add(spec.packageName), "Duplicate package in messaging catalog: " + spec.packageName);
        }

        assertTrue(seen.contains("com.zing.zalo"), "Catalog must include Zalo");
        assertTrue(seen.contains("com.facebook.orca"), "Catalog must include Messenger");
        assertTrue(seen.contains("com.whatsapp"), "Catalog must include WhatsApp");
        assertTrue(seen.contains("org.telegram.messenger"), "Catalog must include Telegram");
        assertTrue(seen.contains("com.viber.voip"), "Catalog must include Viber");
        assertTrue(seen.contains("jp.naver.line.android"), "Catalog must include LINE");
        assertTrue(seen.contains("com.tencent.mm"), "Catalog must include WeChat");
        assertTrue(seen.contains("com.kakao.talk"), "Catalog must include KakaoTalk");
        assertTrue(seen.contains("org.thoughtcrime.securesms"), "Catalog must include Signal");
        assertTrue(seen.contains("com.discord"), "Catalog must include Discord");

        assertTrue(Math.abs(MessagingAppCatalog.APP_ICON_CORNER_RATIO - 0.05f) < 0.0001f,
                "App icon corner ratio must be exactly 5% (0.05f)");

        System.out.println("[MessagingShareHelperTest] PASS (" + catalog.length + " unique messaging apps & 5% corner ratio verified)");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }
}
