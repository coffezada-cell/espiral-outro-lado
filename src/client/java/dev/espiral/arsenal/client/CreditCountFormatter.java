package dev.espiral.arsenal.client;

/** Compact display text for credit stacks; the actual stack count is never changed. */
public final class CreditCountFormatter {
    private CreditCountFormatter() {}

    public static String format(int count) {
        if (count < 1_000) return Integer.toString(count);
        if (count < 1_000_000) {
            String compact = withSuffix(count, 1_000, "k");
            return compact.length() <= 4 ? compact : "1m";
        }
        if (count < 1_000_000_000) {
            String compact = withSuffix(count, 1_000_000, "m");
            return compact.length() <= 4 ? compact : "1b";
        }
        return withSuffix(count, 1_000_000_000, "b");
    }

    private static String withSuffix(long count, long unit, String suffix) {
        if (count < unit * 10) {
            long tenths = (count * 10 + unit / 2) / unit;
            if (tenths < 100) {
                long whole = tenths / 10;
                long fraction = tenths % 10;
                return fraction == 0 ? whole + suffix : whole + "." + fraction + suffix;
            }
        }
        return ((count + unit / 2) / unit) + suffix;
    }
}
