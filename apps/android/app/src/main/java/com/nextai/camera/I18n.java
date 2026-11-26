package com.nextai.camera;

import android.content.Context;
import android.util.Log;

import com.nextai.camera.i18n.I18nCatalogParser;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/**
 * Internationalization (i18n) facade supporting all 50 worldwide languages.
 * Default language: English ("en"). Non-English translations are loaded lazily
 * from assets/i18n/translations.json (100% key parity across all 50 languages).
 */
public final class I18n {

    private static final String TAG = "TimeNowI18n";
    private static final String ASSET_PATH = "i18n/translations.json";
    private static final Charset UTF8 = Charset.forName("UTF-8");

    public static final class LangItem {
        public final String code;
        public final String englishName;
        public final String nativeName;
        public final String flag;
        public final String countryCode;

        public LangItem(String code, String englishName, String nativeName, String flag) {
            this(code, englishName, nativeName, flag, deriveCountryCode(code));
        }

        public LangItem(String code, String englishName, String nativeName, String flag, String countryCode) {
            this.code = code;
            this.englishName = englishName;
            this.nativeName = nativeName;
            this.flag = flag;
            this.countryCode = countryCode;
        }

        private static String deriveCountryCode(String code) {
            if ("en".equalsIgnoreCase(code)) return "us";
            if ("vi".equalsIgnoreCase(code)) return "vn";
            return code != null ? code.toLowerCase(Locale.US) : "us";
        }
    }

    public static final LangItem[] LANGUAGES = new LangItem[] {
        new LangItem("en", "English (Default)", "English", "🇺🇸", "us"),
        new LangItem("vi", "Vietnamese", "Tiếng Việt", "🇻🇳", "vn"),
        new LangItem("zh-CN", "Chinese (Simplified)", "简体中文", "🇨🇳", "cn"),
        new LangItem("zh-TW", "Chinese (Traditional)", "繁體中文", "🇹🇼", "tw"),
        new LangItem("es", "Spanish", "Español", "🇪🇸", "es"),
        new LangItem("hi", "Hindi", "हिन्दी", "🇮🇳", "in"),
        new LangItem("ar", "Arabic", "العربية", "🇸🇦", "sa"),
        new LangItem("pt", "Portuguese", "Português", "🇧🇷", "pt"),
        new LangItem("bn", "Bengali", "বাংলা", "🇧🇩", "bd"),
        new LangItem("ru", "Russian", "Русский", "🇷🇺", "ru"),
        new LangItem("ja", "Japanese", "日本語", "🇯🇵", "jp"),
        new LangItem("de", "German", "Deutsch", "🇩🇪", "de"),
        new LangItem("ko", "Korean", "한국어", "🇰🇷", "kr"),
        new LangItem("fr", "French", "Français", "🇫🇷", "fr"),
        new LangItem("tr", "Turkish", "Türkçe", "🇹🇷", "tr"),
        new LangItem("it", "Italian", "Italiano", "🇮🇹", "it"),
        new LangItem("id", "Indonesian", "Bahasa Indonesia", "🇮🇩", "id"),
        new LangItem("th", "Thai", "ไทย", "🇹🇭", "th"),
        new LangItem("pl", "Polish", "Polski", "🇵🇱", "pl"),
        new LangItem("uk", "Ukrainian", "Українська", "🇺🇦", "ua"),
        new LangItem("nl", "Dutch", "Nederlands", "🇳🇱", "nl"),
        new LangItem("ms", "Malay", "Bahasa Melayu", "🇲🇾", "my"),
        new LangItem("fil", "Filipino / Tagalog", "Filipino", "🇵🇭", "ph"),
        new LangItem("fa", "Persian", "فارسی", "🇮🇷", "ir"),
        new LangItem("ur", "Urdu", "اردو", "🇵🇰", "pk"),
        new LangItem("ta", "Tamil", "தமிழ்", "🇮🇳", "in"),
        new LangItem("te", "Telugu", "తెలుగు", "🇮🇳", "in"),
        new LangItem("mr", "Marathi", "मराठी", "🇮🇳", "in"),
        new LangItem("gu", "Gujarati", "ગુજરાતી", "🇮🇳", "in"),
        new LangItem("kn", "Kannada", "ಕನ್ನಡ", "🇮🇳", "in"),
        new LangItem("ml", "Malayalam", "മലയാളം", "🇮🇳", "in"),
        new LangItem("pa", "Punjabi", "ਪੰਜਾਬੀ", "🇮🇳", "in"),
        new LangItem("ro", "Romanian", "Română", "🇷🇴", "ro"),
        new LangItem("el", "Greek", "Ελληνικά", "🇬🇷", "gr"),
        new LangItem("cs", "Czech", "Čeština", "🇨🇿", "cz"),
        new LangItem("sv", "Swedish", "Svenska", "🇸🇪", "se"),
        new LangItem("hu", "Hungarian", "Magyar", "🇭🇺", "hu"),
        new LangItem("he", "Hebrew", "עברית", "🇮🇱", "il"),
        new LangItem("da", "Danish", "Dansk", "🇩🇰", "dk"),
        new LangItem("fi", "Finnish", "Suomi", "🇫🇮", "fi"),
        new LangItem("no", "Norwegian", "Norsk", "🇳🇴", "no"),
        new LangItem("sk", "Slovak", "Slovenčina", "🇸🇰", "sk"),
        new LangItem("bg", "Bulgarian", "Български", "🇧🇬", "bg"),
        new LangItem("hr", "Croatian", "Hrvatski", "🇭🇷", "hr"),
        new LangItem("sr", "Serbian", "Српски", "🇷🇸", "rs"),
        new LangItem("ca", "Catalan", "Català", "🇪🇸", "es"),
        new LangItem("lt", "Lithuanian", "Lietuvių", "🇱🇹", "lt"),
        new LangItem("sl", "Slovenian", "Slovenščina", "🇸🇮", "si"),
        new LangItem("my", "Burmese", "မြန်မာ", "🇲🇲", "mm"),
        new LangItem("km", "Khmer", "ខ្មែរ", "🇰🇭", "kh")
    };

    private static volatile Context sAppContext;
    private static volatile Map<String, Map<String, String>> sCatalog;

    private I18n() {}

    public static void init(Context ctx) {
        if (ctx != null) {
            sAppContext = ctx.getApplicationContext();
        }
    }

    public static String tr(WatermarkModel model, String key) {
        String langCode = (model != null) ? model.languageCode : "en";
        return trCode(langCode, key);
    }

    public static String trCode(String langCode, String key) {
        if (key == null) return "";
        String canonicalKey = I18nCatalogParser.resolveCanonicalKey(key);
        String enText = I18nCatalogParser.getEnglishText(canonicalKey);
        String normalizedLang = I18nCatalogParser.normalizeLangCode(langCode);
        if ("en".equals(normalizedLang)) {
            return enText;
        }
        Map<String, Map<String, String>> catalog = ensureCatalogLoaded();
        Map<String, String> langMap = catalog.get(normalizedLang);
        if (langMap != null) {
            String translated = langMap.get(canonicalKey);
            if (translated != null && !translated.isEmpty()) return translated;
            String direct = langMap.get(key);
            if (direct != null && !direct.isEmpty()) return direct;
        }
        return enText;
    }

    public static String getCurrentLanguageLabel(WatermarkModel model) {
        LangItem item = findLanguage(model != null ? model.languageCode : "en");
        return item.nativeName;
    }

    public static LangItem findLanguage(String code) {
        if (code != null) {
            for (LangItem item : LANGUAGES) {
                if (item.code.equalsIgnoreCase(code)) {
                    return item;
                }
            }
        }
        return LANGUAGES[0];
    }

    private static Map<String, Map<String, String>> ensureCatalogLoaded() {
        Map<String, Map<String, String>> cached = sCatalog;
        if (cached != null) return cached;
        synchronized (I18n.class) {
            if (sCatalog != null) return sCatalog;
            Context ctx = sAppContext;
            if (ctx == null) {
                Log.w(TAG, "I18n.init(Context) not called before translation lookup; falling back to EN");
                return Collections.emptyMap();
            }
            sCatalog = loadCatalogFromAssets(ctx);
            return sCatalog;
        }
    }

    private static Map<String, Map<String, String>> loadCatalogFromAssets(Context ctx) {
        InputStream in = null;
        try {
            in = ctx.getAssets().open(ASSET_PATH);
            ByteArrayOutputStream out = new ByteArrayOutputStream(32768);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            String json = new String(out.toByteArray(), UTF8);
            Map<String, Map<String, String>> parsed = I18nCatalogParser.parseCatalogJson(json);
            Log.i(TAG, "Loaded i18n catalog: " + parsed.size() + " non-EN languages");
            return parsed;
        } catch (Throwable t) {
            Log.e(TAG, "Failed to load " + ASSET_PATH + ": " + t.getMessage(), t);
            return Collections.emptyMap();
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable closeErr) {
                    Log.w(TAG, "Failed closing i18n asset stream", closeErr);
                }
            }
        }
    }
}
