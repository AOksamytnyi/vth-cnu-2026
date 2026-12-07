package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micronaut.http.client.exceptions.HttpClientResponseException;
import jakarta.inject.Singleton;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryItem;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.RatingChange;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

@Singleton
public class MatchApplicationService {

    private static final Logger log = LoggerFactory.getLogger(MatchApplicationService.class);

    private final MatchRepository matchRepository;
    private final RankCalculatorClient rankClient;
    private final RosterServiceClient rosterClient;

    public MatchApplicationService(MatchRepository matchRepository,
                                   RankCalculatorClient rankClient,
                                   RosterServiceClient rosterClient) {
        this.matchRepository = matchRepository;
        this.rankClient = rankClient;
        this.rosterClient = rosterClient;
    }

    public Match submitMatch(Match match, String token) {
        String rosterId = match.getRosterId();

        verifyRosterLocked(rosterId, token);

        var perf = match.getPerformance();
        var rankRes = rankClient.calculateRating(new RankCalculatorClient.RankCalculationRequest(
            match.getResult() == MatchResult.WIN, match.getRoundMargin(),
            perf.kills(), perf.deaths(), perf.assists(), perf.combatScore(), perf.afk()
        ));
        log.info("submitMatch - rank calc: deltaRR={}, tierStatus={}", rankRes.deltaRR(), rankRes.tierStatus());
        match.applyRating(new RatingChange(rankRes.deltaRR(), rankRes.tierStatus()));

        archiveRoster(rosterId, token);

        try {
            matchRepository.save(match);
        } catch (Exception e) {
            compensate(rosterId, token);
            throw new DomainException("PERSIST_FAILED", "Failed to persist match: " + e.getMessage());
        }

        log.info("submitMatch - match recorded: matchId={}", match.getId());
        return match;
    }

    public List<MatchHistoryItem> getMatchHistory(String playerId) {
        return matchRepository.findHistoryByPlayerId(playerId);
    }

    private void verifyRosterLocked(String rosterId, String token) {
        RosterServiceClient.RosterResponse roster;
        try {
            roster = rosterClient.getRoster(rosterId, token);
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 404) {
                throw new DomainException("ROSTER_NOT_FOUND", "Roster not found for roster " + rosterId);
            }
            throw new DomainException("ROSTER_UNAVAILABLE", "Could not verify roster status for roster " + rosterId + ": " + e.getMessage());
        } catch (Exception e) {
            throw new DomainException("ROSTER_UNAVAILABLE", "Could not verify roster status for roster " + rosterId + ": " + e.getMessage());
        }

        if ("ARCHIVED".equals(roster.status())) {
            log.warn("submitMatch - roster {} is ARCHIVED (already submitted), rejecting", rosterId);
            throw new DomainException("MATCH_ALREADY_SUBMITTED", "Match already submitted for roster " + rosterId);
        }
        if (!"LOCKED".equals(roster.status())) {
            log.warn("submitMatch - roster {} is {} (not LOCKED), rejecting", rosterId, roster.status());
            throw new DomainException("ROSTER_NOT_LOCKED",
                "Roster must be LOCKED before match submission (current status: " + roster.status() + ")");
        }
    }

    private void archiveRoster(String rosterId, String token) {
        try {
            rosterClient.archiveRoster(rosterId, token);
            log.info("submitMatch - roster {} archived", rosterId);
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 409) {
                log.warn("submitMatch - roster {} already archived (409), client inconsistent", rosterId);
                throw new DomainException("MATCH_ALREADY_SUBMITTED", "Match already submitted for roster " + rosterId);
            }
            throw new DomainException("ARCHIVE_FAILED", "Failed to archive roster " + rosterId + ": " + e.getMessage());
        } catch (Exception e) {
            throw new DomainException("ARCHIVE_FAILED", "Failed to archive roster " + rosterId + ": " + e.getMessage());
        }
    }

    private void compensate(String rosterId, String token) {
        try {
            rosterClient.unarchiveRoster(rosterId, token);
            log.info("submitMatch - compensated: roster {} unarchived", rosterId);
        } catch (Exception e) {
            log.warn("submitMatch - compensation failed for roster {}: {}", rosterId, e.getMessage());
        }
    }
}
