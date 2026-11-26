package com.nextai.camera.i18n;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java i18n canonical English catalog + zero-dependency 2-level JSON parser.
 * Runs identically on Android runtime and pure-JVM unit tests.
 */
public final class I18nCatalogParser {

    private static final Map<String, String> EN_STRINGS = buildEnglishCatalog();
    private static final Map<String, String> EN_TEXT_TO_KEY = buildReverseIndex(EN_STRINGS);

    private I18nCatalogParser() {}

    public static Map<String, String> getEnglishStrings() {
        return EN_STRINGS;
    }

    public static String resolveCanonicalKey(String keyOrEnglish) {
        if (keyOrEnglish == null) return "";
        if (EN_STRINGS.containsKey(keyOrEnglish)) return keyOrEnglish;
        String mapped = EN_TEXT_TO_KEY.get(keyOrEnglish);
        return mapped != null ? mapped : keyOrEnglish;
    }

    public static String getEnglishText(String keyOrEnglish) {
        if (keyOrEnglish == null) return "";
        String direct = EN_STRINGS.get(keyOrEnglish);
        if (direct != null) return direct;
        return keyOrEnglish;
    }

    public static String normalizeLangCode(String code) {
        if (code == null) return "en";
        String trimmed = code.trim();
        return trimmed.isEmpty() ? "en" : trimmed.toLowerCase(Locale.US);
    }

    /**
     * Parses a 2-level JSON object: { "langCode": { "key": "translatedText", ... }, ... }
     * Keys in outer map are normalized to lowercase language codes (e.g. "zh-tw").
     */
    public static Map<String, Map<String, String>> parseCatalogJson(String json) {
        Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
        if (json == null || json.isEmpty()) return result;
        JsonCursor cur = new JsonCursor(json);
        cur.skipWs();
        if (!cur.consume('{')) {
            throw new IllegalArgumentException("Expected root '{' in translations JSON");
        }
        cur.skipWs();
        while (!cur.eof() && cur.peek() != '}') {
            String langKey = normalizeLangCode(cur.readString());
            cur.skipWs();
            if (!cur.consume(':')) {
                throw new IllegalArgumentException("Expected ':' after language key: " + langKey);
            }
            cur.skipWs();
            Map<String, String> langMap = readStringObject(cur);
            result.put(langKey, langMap);
            cur.skipWs();
            cur.consume(',');
            cur.skipWs();
        }
        return result;
    }

    private static Map<String, String> readStringObject(JsonCursor cur) {
        Map<String, String> map = new HashMap<String, String>();
        if (!cur.consume('{')) {
            throw new IllegalArgumentException("Expected '{' for language dictionary at pos " + cur.pos);
        }
        cur.skipWs();
        while (!cur.eof() && cur.peek() != '}') {
            String key = cur.readString();
            cur.skipWs();
            if (!cur.consume(':')) {
                throw new IllegalArgumentException("Expected ':' after entry key: " + key);
            }
            cur.skipWs();
            String val = cur.readString();
            map.put(key, val);
            cur.skipWs();
            cur.consume(',');
            cur.skipWs();
        }
        if (!cur.consume('}')) {
            throw new IllegalArgumentException("Unterminated object in translations JSON");
        }
        return map;
    }

    private static final class JsonCursor {
        private final String src;
        private int pos;

        JsonCursor(String src) {
            this.src = src;
            this.pos = (src.length() > 0 && src.charAt(0) == '\uFEFF') ? 1 : 0;
        }

        boolean eof() {
            return pos >= src.length();
        }

        char peek() {
            return src.charAt(pos);
        }

        void skipWs() {
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        boolean consume(char expected) {
            if (pos < src.length() && src.charAt(pos) == expected) {
                pos++;
                return true;
            }
            return false;
        }

        String readString() {
            if (!consume('"')) {
                throw new IllegalArgumentException("Expected '\"' at pos " + pos);
            }
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    sb.append(readEscape());
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string");
        }

        private char readEscape() {
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Truncated escape sequence");
            }
            char esc = src.charAt(pos++);
            switch (esc) {
                case '"': return '"';
                case '\\': return '\\';
                case '/': return '/';
                case 'b': return '\b';
                case 'f': return '\f';
                case 'n': return '\n';
                case 'r': return '\r';
                case 't': return '\t';
                case 'u':
                    if (pos + 4 > src.length()) {
                        throw new IllegalArgumentException("Truncated unicode escape");
                    }
                    int code = Integer.parseInt(src.substring(pos, pos + 4), 16);
                    pos += 4;
                    return (char) code;
                default:
                    return esc;
            }
        }
    }

    private static Map<String, String> buildReverseIndex(Map<String, String> enMap) {
        Map<String, String> rev = new HashMap<String, String>();
        for (Map.Entry<String, String> entry : enMap.entrySet()) {
            if (!rev.containsKey(entry.getValue())) {
                rev.put(entry.getValue(), entry.getKey());
            }
        }
        return Collections.unmodifiableMap(rev);
    }

    private static Map<String, String> buildEnglishCatalog() {
        Map<String, String> m = new LinkedHashMap<String, String>();
        // Home Camera & Mode Tabs
        m.put("verify_photos", "Verify Photos");
        m.put("plus", "Plus");
        m.put("preview", "Preview");
        m.put("templates", "Templates");
        m.put("reports", "Reports");
        m.put("video", "Video");
        m.put("photo", "Photo");
        m.put("clock", "Clock");
        m.put("checklist", "Checklist");
        m.put("login_teamspace", "Log in to Teamspace  →");
        m.put("off_work", "Off Work");
        m.put("working", "Working");
        m.put("timesheet", "Timesheet");
        m.put("clock_in", "Clock In");
        m.put("clock_out", "Clock Out");
        m.put("start_break", "Start Break");
        m.put("end_break", "End Break");
        // Templates, Stamp Edit & Add Logo
        m.put("select_template", "Select your template");
        m.put("brands", "Brands");
        m.put("explore", "Explore");
        m.put("all", "All");
        m.put("ok", "OK");
        m.put("save", "Save");
        m.put("cancel", "Cancel");
        m.put("share", "Share");
        m.put("edit", "Edit");
        m.put("edit_stamp", "Edit Stamp");
        m.put("edit_note", "Edit Note");
        m.put("edit_location", "Edit Location & Maps");
        m.put("add_logo", "Add logo");
        m.put("make_professional", "Make your photos more professional");
        m.put("select_from_album", "Select from album");
        m.put("search_from_web", "Search from Web");
        m.put("generate_logo_by_text", "Generate logo by text");
        m.put("ai_logo_generator", "AI Logo Generator");
        // Settings Drawer & Full Settings
        m.put("settings", "Settings");
        m.put("language", "Language");
        m.put("rate_us", "Rate Us");
        m.put("contact_us", "Contact Us");
        m.put("share_app", "Share App");
        m.put("replay_feature_guide", "Replay Feature Guide");
        m.put("work_reminders", "Work Reminders (08:00 • 12:00 • 17:00)");
        m.put("time_now_plans", "Time Now Plans");
        m.put("remove_ads_offer", "Remove Ads — 50% OFF Today");
        m.put("ratio", "Ratio");
        m.put("timer", "Timer");
        m.put("off", "Off");
        m.put("resolution", "Resolution");
        m.put("more", "More");
        m.put("verify_photo", "Verify Photo");
        m.put("show_logo", "Show Logo");
        m.put("save_original_photo", "Save Original Photo");
        m.put("grid_lines", "Grid Lines");
        m.put("leveler", "Leveler");
        m.put("shutter_sound", "Shutter Sound");
        m.put("photo_code", "Photo Code (Side)");
        m.put("feedback", "Feedback");
        m.put("network_connection", "Network & Connection");
        m.put("ad_free_pass", "Ad-Free Pass (30 min)");
        // Onboarding, Intro & Language Picker
        m.put("intro_step1_title", "Real-Time GPS & Timestamp");
        m.put("intro_step1_sub", "Add tamper-proof time, live map pin, coordinates, and brand logo to every photo & video.");
        m.put("intro_step2_title", "42+ Industry Templates");
        m.put("intro_step2_sub", "Ready-made templates for construction, attendance clock-in, delivery proof, and patrol logs.");
        m.put("intro_continue", "Continue");
        m.put("intro_skip", "Skip");
        m.put("intro_slide2_pill", "42+ Templates • HD Photo & Video with Live Audio");
        m.put("select_language", "Select Language");
        m.put("select_language_sub", "Choose your preferred language for menus & watermarks (50 languages supported):");
        m.put("search_language_hint", "Search language (English, Tiếng Việt...)");
        m.put("step_3_of_4", "Step 3 / 4");
        m.put("default_tag", "Default");
        m.put("trusted_by", "Trusted by thousands\nof companies");
        m.put("get_started", "Get Started");
        // Teamspace, Rate Us, Feedback & Exit Confirm
        m.put("time_track_feature", "Time Track Feature");
        m.put("got_it", "Got it");
        m.put("space_for_photos", "A space for Time Now photos");
        m.put("wont_clutter", "Won't clutter your personal gallery");
        m.put("continue_google", "Continue with Google");
        m.put("joining_team", "Joining a Team?");
        m.put("rate_title", "Enjoying Time Now Camera?");
        m.put("rate_desc", "Enjoying Time Now? We will be very grateful if you give us a 5-star rating on store!");
        m.put("vote_google_play", "Vote App on Google Play");
        m.put("rate_now", "Rate Now");
        m.put("no_thanks", "No, Thanks");
        m.put("send_feedback", "Send Feedback");
        m.put("exit_title", "Exit App?");
        m.put("exit_subtitle", "Are you sure you want to close Time Now?");
        m.put("exit_confirm", "Exit");
        m.put("exit_stay", "Stay");
        // Paywall, Ads Policy & Limited Offer
        m.put("paywall_title", "Upgrade to Time Now VIP");
        m.put("paywall_subtitle", "Unlock Pro GPS Stamps, Cloud Sync & Ad-Free");
        m.put("paywall_optional_notice", "Subscription is optional — continue Free Basic anytime");
        m.put("paywall_perk_1", "Unlimited 42+ Pro GPS & Watermark Templates");
        m.put("paywall_perk_2", "100% Ad-Free & Clean Instant Stamps");
        m.put("paywall_perk_3", "Custom Brand Logo, Colors & Project Notes");
        m.put("paywall_perk_4", "HD Video / Photo + Auto Cloud Sync");
        m.put("paywall_free_basic", "Continue with Free Basic");
        m.put("paywall_terms", "Terms");
        m.put("paywall_privacy", "Privacy");
        m.put("paywall_restore", "Restore Purchase");
        m.put("paywall_vip_active", "VIP Plan Active ✓");
        m.put("ads_policy_title", "Time Now Ads Policy");
        m.put("ads_about_pill", "About ads");
        m.put("ads_one_per_day_title", "Only one ad per day");
        m.put("ads_one_per_day_desc", "Ads keep Time Now free, and you can turn them off anytime.");
        m.put("ads_per_day_badge", "1 per day");
        m.put("ads_remove_btn", "Remove ads");
        m.put("offer_badge", "LIMITED OFFER — 50% OFF TODAY");
        m.put("offer_title", "Save 50% on Time Now Plus Today");
        m.put("offer_desc", "Access all 42 industry watermark templates, ad-free captures, cloud auto-sync, and PDF/Excel/KMZ batch exports with free trial today.");
        m.put("offer_claim_btn", "Claim 50% OFF Today");
        m.put("offer_maybe_later", "Maybe Later");
        return Collections.unmodifiableMap(m);
    }
}
