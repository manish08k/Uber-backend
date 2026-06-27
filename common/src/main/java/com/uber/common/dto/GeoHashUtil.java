package com.uber.common.dto;

public class GeoHashUtil {

    private static final char[] BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz".toCharArray();
    private static final int[] BITS = {16, 8, 4, 2, 1};

    public static String encode(double lat, double lon, int precision) {
        double[] latRange = {-90.0, 90.0};
        double[] lonRange = {-180.0, 180.0};
        StringBuilder hash = new StringBuilder();
        boolean isEven = true;
        int bit = 0, ch = 0;

        while (hash.length() < precision) {
            double mid;
            if (isEven) {
                mid = (lonRange[0] + lonRange[1]) / 2;
                if (lon > mid) { ch |= BITS[bit]; lonRange[0] = mid; }
                else lonRange[1] = mid;
            } else {
                mid = (latRange[0] + latRange[1]) / 2;
                if (lat > mid) { ch |= BITS[bit]; latRange[0] = mid; }
                else latRange[1] = mid;
            }
            isEven = !isEven;
            if (bit < 4) { bit++; }
            else { hash.append(BASE32[ch]); ch = 0; bit = 0; }
        }
        return hash.toString();
    }

    public static double[] decode(String geohash) {
        double[] latRange = {-90.0, 90.0};
        double[] lonRange = {-180.0, 180.0};
        boolean isEven = true;

        for (char c : geohash.toCharArray()) {
            int cd = new String(BASE32).indexOf(c);
            for (int mask : BITS) {
                double[] range = isEven ? lonRange : latRange;
                double mid = (range[0] + range[1]) / 2;
                if ((cd & mask) != 0) range[0] = mid;
                else range[1] = mid;
                isEven = !isEven;
            }
        }
        return new double[]{(latRange[0] + latRange[1]) / 2, (lonRange[0] + lonRange[1]) / 2};
    }

    public static String[] neighbors(String geohash) {
        double[] center = decode(geohash);
        int precision = geohash.length();
        double latErr = (90.0 / Math.pow(2, 2.5 * precision - (precision % 2 == 0 ? 0 : 0.5)));
        double lonErr = (180.0 / Math.pow(2, 2.5 * precision - (precision % 2 == 0 ? 0.5 : 0)));

        return new String[]{
            encode(center[0] + latErr, center[1], precision),
            encode(center[0] - latErr, center[1], precision),
            encode(center[0], center[1] + lonErr, precision),
            encode(center[0], center[1] - lonErr, precision),
            encode(center[0] + latErr, center[1] + lonErr, precision),
            encode(center[0] + latErr, center[1] - lonErr, precision),
            encode(center[0] - latErr, center[1] + lonErr, precision),
            encode(center[0] - latErr, center[1] - lonErr, precision)
        };
    }
}
