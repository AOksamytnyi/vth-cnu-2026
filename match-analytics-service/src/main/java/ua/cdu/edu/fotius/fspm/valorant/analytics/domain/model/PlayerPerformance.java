package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

public record PlayerPerformance(int kills, int deaths, int assists, int combatScore, boolean afk) {

    public PlayerPerformance {
        if (kills < 0 || deaths < 0 || assists < 0 || combatScore < 0) {
            throw new DomainException("INVALID_PERFORMANCE", "Kills, deaths, assists and combat score must not be negative");
        }
    }
}
