package com.uber.matching.algorithm;

import java.util.*;

public class HungarianMatcher {

    public static int[] solve(double[][] costMatrix) {
        int n = costMatrix.length;
        int m = costMatrix[0].length;
        double[] u = new double[n + 1];
        double[] v = new double[m + 1];
        int[] p = new int[m + 1];
        int[] way = new int[m + 1];

        for (int i = 1; i <= n; i++) {
            p[0] = i;
            int j0 = 0;
            double[] minVal = new double[m + 1];
            boolean[] used = new boolean[m + 1];
            Arrays.fill(minVal, Double.MAX_VALUE);

            do {
                used[j0] = true;
                int i0 = p[j0], j1 = -1;
                double delta = Double.MAX_VALUE;

                for (int j = 1; j <= m; j++) {
                    if (!used[j]) {
                        double cur = costMatrix[i0 - 1][j - 1] - u[i0] - v[j];
                        if (cur < minVal[j]) {
                            minVal[j] = cur;
                            way[j] = j0;
                        }
                        if (minVal[j] < delta) {
                            delta = minVal[j];
                            j1 = j;
                        }
                    }
                }

                for (int j = 0; j <= m; j++) {
                    if (used[j]) {
                        u[p[j]] += delta;
                        v[j] -= delta;
                    } else {
                        minVal[j] -= delta;
                    }
                }
                j0 = j1;
            } while (p[j0] != 0);

            do {
                p[j0] = p[way[j0]];
                j0 = way[j0];
            } while (j0 != 0);
        }

        int[] assignment = new int[n];
        for (int j = 1; j <= m; j++) {
            if (p[j] != 0) assignment[p[j] - 1] = j - 1;
        }
        return assignment;
    }

    public static List<MatchPair> batchMatch(
        List<String> riderIds,
        List<String> driverIds,
        double[][] distanceMatrix
    ) {
        int[] assignment = solve(distanceMatrix);
        List<MatchPair> pairs = new ArrayList<>();
        for (int i = 0; i < riderIds.size(); i++) {
            if (assignment[i] < driverIds.size()) {
                pairs.add(new MatchPair(riderIds.get(i), driverIds.get(assignment[i]),
                    distanceMatrix[i][assignment[i]]));
            }
        }
        return pairs;
    }

    public record MatchPair(String riderId, String driverId, double cost) {}
}
