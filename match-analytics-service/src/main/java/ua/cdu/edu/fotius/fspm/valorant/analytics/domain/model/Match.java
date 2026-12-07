package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import java.util.UUID;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

public class Match {

    private final String id;
    private final String rosterId;
    private final String playerId;
    private final String mapName;
    private final MatchResult result;
    private final int roundMargin;
    private final PlayerPerformance performance;
    private RatingChange ratingChange;

    private Match(String id, String rosterId, String playerId, String mapName,
                  MatchResult result, int roundMargin, PlayerPerformance performance) {
        if (rosterId == null || rosterId.isBlank()) {
            throw new DomainException("INVALID_MATCH", "Roster id is required");
        }
        if (playerId == null || playerId.isBlank()) {
            throw new DomainException("INVALID_MATCH", "Player id is required");
        }
        if (roundMargin < 0) {
            throw new DomainException("INVALID_MATCH", "Round margin must not be negative");
        }
        this.id = id;
        this.rosterId = rosterId;
        this.playerId = playerId;
        this.mapName = mapName;
        this.result = result;
        this.roundMargin = roundMargin;
        this.performance = performance;
    }

    public static Match create(String rosterId, String playerId, String mapName,
                               MatchResult result, int roundMargin, PlayerPerformance performance) {
        return new Match(UUID.randomUUID().toString(), rosterId, playerId, mapName, result, roundMargin, performance);
    }

    public void applyRating(RatingChange ratingChange) {
        this.ratingChange = ratingChange;
    }

    public String getId() { return id; }
    public String getRosterId() { return rosterId; }
    public String getPlayerId() { return playerId; }
    public String getMapName() { return mapName; }
    public MatchResult getResult() { return result; }
    public int getRoundMargin() { return roundMargin; }
    public PlayerPerformance getPerformance() { return performance; }
    public RatingChange getRatingChange() { return ratingChange; }
}
