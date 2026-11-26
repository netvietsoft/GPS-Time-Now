package com.nextai.camera;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Pure-Java SKU catalog, base plan mapping, and pricing lookup for Google Play Billing.
 * Synchronized 1:1 with Play Console subscription configuration (Subcription.txt).
 */
public final class PlayBillingCatalog {

    public static final String SKU_PLUS_WEEKLY = "timenow_premium";
    public static final String SKU_PLUS_MONTHLY = "timenow_premium_monthly";
    public static final String SKU_PLUS_ANNUAL = "timenow_premium_yearly";
    public static final String SKU_PLUS_LIFETIME = "nextai_timenow_plus_lifetime";

    public static final String BASE_PLAN_WEEKLY = "weekly";
    public static final String BASE_PLAN_MONTHLY = "monthly";
    public static final String BASE_PLAN_ANNUAL = "yearly";

    public static final String SKU_BIZ_ANNUAL = "nextai_teamspace_biz_annual";
    public static final String SKU_BIZ_MONTHLY = "nextai_teamspace_biz_monthly";
    public static final String SKU_BIZ_ENTERPRISE = "nextai_teamspace_biz_enterprise";

    private static final Map<String, Double> PRICE_USD_MAP = buildPriceMap();
    private static final Map<String, String> BASE_PLAN_MAP = buildBasePlanMap();

    private PlayBillingCatalog() {
    }

    private static Map<String, Double> buildPriceMap() {
        Map<String, Double> map = new HashMap<String, Double>();
        map.put(SKU_PLUS_WEEKLY, 3.99);
        map.put(SKU_PLUS_MONTHLY, 9.99);
        map.put(SKU_PLUS_ANNUAL, 49.99);
        map.put(SKU_PLUS_LIFETIME, 49.99);
        map.put(SKU_BIZ_MONTHLY, 19.99);
        map.put(SKU_BIZ_ANNUAL, 99.99);
        map.put(SKU_BIZ_ENTERPRISE, 199.99);
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> buildBasePlanMap() {
        Map<String, String> map = new HashMap<String, String>();
        map.put(SKU_PLUS_WEEKLY, BASE_PLAN_WEEKLY);
        map.put(SKU_PLUS_MONTHLY, BASE_PLAN_MONTHLY);
        map.put(SKU_PLUS_ANNUAL, BASE_PLAN_ANNUAL);
        return Collections.unmodifiableMap(map);
    }

    public static String getProductId(boolean isBusiness, int skuIndex) {
        if (isBusiness) {
            if (skuIndex == 1) return SKU_BIZ_MONTHLY;
            if (skuIndex == 2) return SKU_BIZ_ENTERPRISE;
            return SKU_BIZ_ANNUAL;
        }
        if (skuIndex == 1) return SKU_PLUS_MONTHLY;
        if (skuIndex == 2) return SKU_PLUS_LIFETIME;
        if (skuIndex == 3) return SKU_PLUS_WEEKLY;
        return SKU_PLUS_ANNUAL;
    }

    public static String getBasePlanId(String productId) {
        if (productId == null) return "";
        String basePlan = BASE_PLAN_MAP.get(productId);
        return basePlan != null ? basePlan : "";
    }

    public static double getPriceUsdForProduct(String productId) {
        if (productId == null) return 49.99;
        Double price = PRICE_USD_MAP.get(productId);
        return price != null ? price : 49.99;
    }

    public static boolean isInAppProduct(String productId) {
        return SKU_PLUS_LIFETIME.equals(productId);
    }

    public static boolean isEntitledVipProduct(String productId) {
        return productId != null && PRICE_USD_MAP.containsKey(productId);
    }
}
