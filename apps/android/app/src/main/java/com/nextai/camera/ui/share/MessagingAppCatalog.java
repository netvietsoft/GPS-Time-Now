package com.nextai.camera.ui.share;

/**
 * Pure-Java immutable catalog of 60 popular global & regional messaging/chat packages
 * (Zalo, Messenger, WhatsApp, Telegram, Viber, LINE, WeChat, KakaoTalk, Signal, Discord, etc.)
 * and shared 5% app-icon corner ratio constant.
 */
public final class MessagingAppCatalog {

    public static final float APP_ICON_CORNER_RATIO = 0.05f;

    public static final class Spec {
        public final String packageName;
        public final String defaultLabel;
        public final boolean isSystemSmsFallback;

        public Spec(String packageName, String defaultLabel, boolean isSystemSmsFallback) {
            this.packageName = packageName;
            this.defaultLabel = defaultLabel;
            this.isSystemSmsFallback = isSystemSmsFallback;
        }
    }

    private static final Spec[] ENTRIES = new Spec[]{
        new Spec("com.zing.zalo", "Zalo", false),
        new Spec("com.facebook.orca", "Messenger", false),
        new Spec("com.facebook.mlite", "Messenger", false),
        new Spec("com.whatsapp", "WhatsApp", false),
        new Spec("com.whatsapp.w4b", "WA Business", false),
        new Spec("org.telegram.messenger", "Telegram", false),
        new Spec("org.telegram.messenger.web", "Telegram", false),
        new Spec("org.thunderdog.challegram", "Telegram X", false),
        new Spec("com.viber.voip", "Viber", false),
        new Spec("jp.naver.line.android", "LINE", false),
        new Spec("com.linecorp.linelite", "LINE Lite", false),
        new Spec("com.tencent.mm", "WeChat", false),
        new Spec("com.kakao.talk", "KakaoTalk", false),
        new Spec("org.thoughtcrime.securesms", "Signal", false),
        new Spec("com.discord", "Discord", false),
        new Spec("com.skype.raider", "Skype", false),
        new Spec("com.skype.m2", "Skype Lite", false),
        new Spec("com.instagram.android", "Instagram", false),
        new Spec("com.instagram.barcelona", "Threads", false),
        new Spec("com.snapchat.android", "Snapchat", false),
        new Spec("com.Slack", "Slack", false),
        new Spec("com.microsoft.teams", "Teams", false),
        new Spec("com.google.android.apps.dynamite", "Google Chat", false),
        new Spec("com.google.android.talk", "Hangouts", false),
        new Spec("com.tencent.mobileqq", "QQ", false),
        new Spec("com.tencent.tim", "TIM", false),
        new Spec("com.alibaba.android.rimet", "DingTalk", false),
        new Spec("com.ss.android.lark", "Lark", false),
        new Spec("com.ss.android.lark.kami", "Feishu", false),
        new Spec("com.tencent.wework", "WeCom", false),
        new Spec("jp.ecstudio.chatworkandroid", "Chatwork", false),
        new Spec("com.imo.android.imoim", "imo", false),
        new Spec("com.imo.android.imoimhd", "imo HD", false),
        new Spec("im.thebot.messenger", "BOTIM", false),
        new Spec("com.sgiggle.production", "Tango", false),
        new Spec("com.michatapp.im", "MiChat", false),
        new Spec("ch.threema.app", "Threema", false),
        new Spec("com.wire", "Wire", false),
        new Spec("im.vector.app", "Element", false),
        new Spec("network.loki.messenger", "Session", false),
        new Spec("org.briarproject.briar.android", "Briar", false),
        new Spec("com.mattermost.rn", "Mattermost", false),
        new Spec("com.zulipmobile", "Zulip", false),
        new Spec("com.vkontakte.android", "VK", false),
        new Spec("com.vk.im", "VK Chat", false),
        new Spec("com.icq.mobile.client", "ICQ", false),
        new Spec("ru.mail.mailapp", "Mail.ru", false),
        new Spec("com.groupme.android", "GroupMe", false),
        new Spec("kik.android", "Kik", false),
        new Spec("com.enflick.android.TextNow", "TextNow", false),
        new Spec("com.beeper.android", "Beeper", false),
        new Spec("com.twitter.android", "X", false),
        new Spec("com.zhiliaoapp.musically", "TikTok", false),
        new Spec("com.ss.android.ugc.trill", "TikTok", false),
        new Spec("com.facebook.katana", "Facebook", false),
        new Spec("com.facebook.lite", "Facebook Lite", false),
        new Spec("com.linkedin.android", "LinkedIn", false),
        new Spec("com.google.android.apps.messaging", "Messages", true),
        new Spec("com.samsung.android.messaging", "Messages", true),
        new Spec("com.android.mms", "Messages", true)
    };

    private MessagingAppCatalog() {
    }

    public static Spec[] all() {
        return ENTRIES.clone();
    }
}
