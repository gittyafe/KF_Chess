package org.example.database;

public final class EloCalculator {

    private static final int K_FACTOR = 32;

    public record EloResult(int newRatingA, int newRatingB) {}

    private EloCalculator() {}

    /** @param scoreA 1.0 = A won, 0.0 = A lost, 0.5 = draw */
    public static EloResult calculateNewRatings(int ratingA, int ratingB, double scoreA) {
        double expectedA = 1.0 / (1.0 + Math.pow(10, (ratingB - ratingA) / 400.0));
        double expectedB = 1.0 - expectedA;
        double scoreB = 1.0 - scoreA;

        int newRatingA = (int) Math.round(ratingA + K_FACTOR * (scoreA - expectedA));
        int newRatingB = (int) Math.round(ratingB + K_FACTOR * (scoreB - expectedB));

        return new EloResult(newRatingA, newRatingB);
    }
}
