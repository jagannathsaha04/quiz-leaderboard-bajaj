package com.quiz.service;

import com.quiz.model.LeaderboardEntry;
import com.quiz.model.PollResponse;
import com.quiz.model.QuizEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Core business logic:
 *  1. Accumulate poll responses
 *  2. Deduplicate events by (roundId + participant)
 *  3. Aggregate scores per participant
 *  4. Build a sorted leaderboard
 */
public class LeaderboardService {

    private static final Logger logger = LoggerFactory.getLogger(LeaderboardService.class);

    /**
     * Key  = deduplication key  "roundId::participant"
     * Value = the QuizEvent (score)
     */
    private final Map<String, QuizEvent> seenEvents = new LinkedHashMap<>();

    /**
     * Ingests one poll response, deduplicating its events.
     *
     * @param response the raw API response for a single poll
     */
    public void ingest(PollResponse response) {
        if (response == null || response.getEvents() == null) {
            logger.warn("Received null or empty poll response; skipping.");
            return;
        }

        int newCount  = 0;
        int dupCount  = 0;

        for (QuizEvent event : response.getEvents()) {
            String key = event.getDeduplicationKey();
            if (seenEvents.containsKey(key)) {
                logger.debug("Duplicate event ignored: {}", event);
                dupCount++;
            } else {
                seenEvents.put(key, event);
                logger.debug("New event recorded: {}", event);
                newCount++;
            }
        }

        logger.info("Poll {} → {} new event(s), {} duplicate(s) ignored (total unique so far: {})",
                response.getPollIndex(), newCount, dupCount, seenEvents.size());
    }

    /**
     * Builds the leaderboard sorted by totalScore descending.
     *
     * @return sorted list of LeaderboardEntry objects
     */
    public List<LeaderboardEntry> buildLeaderboard() {
        // Aggregate scores per participant
        Map<String, Integer> scoreMap = new LinkedHashMap<>();

        for (QuizEvent event : seenEvents.values()) {
            scoreMap.merge(event.getParticipant(), event.getScore(), Integer::sum);
        }

        // Build and sort leaderboard
        List<LeaderboardEntry> leaderboard = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : scoreMap.entrySet()) {
            leaderboard.add(new LeaderboardEntry(entry.getKey(), entry.getValue()));
        }
        Collections.sort(leaderboard);   // uses compareTo → descending totalScore

        logger.info("Leaderboard built with {} participant(s).", leaderboard.size());
        return leaderboard;
    }

    /**
     * Computes the grand total score across all (deduplicated) participants.
     *
     * @param leaderboard the already-built leaderboard
     * @return sum of all totalScores
     */
    public int computeGrandTotal(List<LeaderboardEntry> leaderboard) {
        return leaderboard.stream().mapToInt(LeaderboardEntry::getTotalScore).sum();
    }

    /** How many unique events have been collected so far. */
    public int uniqueEventCount() {
        return seenEvents.size();
    }
}
