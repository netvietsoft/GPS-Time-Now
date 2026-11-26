package com.nextai.camera;

/**
 * Pure JVM unit test verifying Google Play Billing SKU catalog, base plans, pricing, and product types
 * aligned 1:1 with Subcription.txt.
 */
public final class PlayBillingCatalogTest {

    public static void main(String[] args) {
        assertEquals("timenow_premium_yearly", PlayBillingCatalog.getProductId(false, 0), "SKU 0 -> yearly");
        assertEquals("timenow_premium_monthly", PlayBillingCatalog.getProductId(false, 1), "SKU 1 -> monthly");
        assertEquals("timenow_premium", PlayBillingCatalog.getProductId(false, 3), "SKU 3 -> weekly");

        assertEquals("yearly", PlayBillingCatalog.getBasePlanId("timenow_premium_yearly"), "Yearly basePlan");
        assertEquals("monthly", PlayBillingCatalog.getBasePlanId("timenow_premium_monthly"), "Monthly basePlan");
        assertEquals("weekly", PlayBillingCatalog.getBasePlanId("timenow_premium"), "Weekly basePlan");

        assertTrue(Math.abs(PlayBillingCatalog.getPriceUsdForProduct("timenow_premium") - 3.99) < 0.001, "Weekly $3.99");
        assertTrue(Math.abs(PlayBillingCatalog.getPriceUsdForProduct("timenow_premium_monthly") - 9.99) < 0.001, "Monthly $9.99");
        assertTrue(Math.abs(PlayBillingCatalog.getPriceUsdForProduct("timenow_premium_yearly") - 49.99) < 0.001, "Yearly $49.99");

        assertTrue(!PlayBillingCatalog.isInAppProduct("timenow_premium"), "Weekly must be SUBS");
        assertTrue(!PlayBillingCatalog.isInAppProduct("timenow_premium_monthly"), "Monthly must be SUBS");
        assertTrue(!PlayBillingCatalog.isInAppProduct("timenow_premium_yearly"), "Yearly must be SUBS");
        assertTrue(PlayBillingCatalog.isEntitledVipProduct("timenow_premium"), "Weekly entitled");
        assertTrue(PlayBillingCatalog.isEntitledVipProduct("timenow_premium_monthly"), "Monthly entitled");
        assertTrue(PlayBillingCatalog.isEntitledVipProduct("timenow_premium_yearly"), "Yearly entitled");
        assertTrue(!PlayBillingCatalog.isEntitledVipProduct("unknown_sku"), "Unknown SKU rejected");

        System.out.println("[PlayBillingCatalogTest] PASS (timenow_premium weekly/monthly/yearly SKUs, basePlans & prices verified)");
    }

    private static void assertEquals(String expected, String actual, String msg) {
        if (!expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
