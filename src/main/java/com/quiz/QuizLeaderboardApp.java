package com.quiz;

import com.quiz.client.QuizApiClient;
import com.quiz.model.LeaderboardEntry;
import com.quiz.model.PollResponse;
import com.quiz.model.SubmitRequest;
import com.quiz.model.SubmitResponse;
import com.quiz.service.LeaderboardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class QuizLeaderboardApp {

    private static final Logger logger = LoggerFactory.getLogger(QuizLeaderboardApp.class);

    // ─── Configuration ────────────────────────────────────────────────────────
    private static final String REG_NO = "RA2311003010048";
    private static final int TOTAL_POLLS = 10;
    private static final long DELAY_BETWEEN_POLLS_MS = 5_000L;
    // ──────────────────────────────────────────────────────────────────────────

    public static void main(String[] args) {

        logger.info("=== Quiz Leaderboard System Starting ===");
        logger.info("Registration Number : {}", REG_NO);
        logger.info("Total polls         : {}", TOTAL_POLLS);
        logger.info("Delay between polls : {} ms", DELAY_BETWEEN_POLLS_MS);
        logger.info("=========================================");

        QuizApiClient apiClient = new QuizApiClient(REG_NO);
        LeaderboardService service = new LeaderboardService();

        // ── Step 1 & 2: Poll with retry ──────────────────────────────────────
        for (int poll = 0; poll < TOTAL_POLLS; poll++) {

            boolean success = false;

            for (int attempt = 1; attempt <= 5; attempt++) {
                try {
                    logger.info("--- Executing poll {}/{} (attempt {}/5) ---",
                            poll, TOTAL_POLLS - 1, attempt);

                    PollResponse response = apiClient.poll(poll);
                    service.ingest(response);

                    success = true;
                    break; // ✅ exit retry loop on success

                } catch (Exception e) {
                    logger.error("Error during poll {} (attempt {}/5): {}",
                            poll, attempt, e.getMessage());

                    if (attempt < 5) {
                        logger.info("Retrying poll {} in 2 seconds...", poll);
                        try {
                            Thread.sleep(2000);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
            }

            if (!success) {
                logger.error("❌ Poll {} failed after 5 attempts. Skipping...", poll);
            }

            // mandatory delay between polls
            if (poll < TOTAL_POLLS - 1) {
                logger.info("Waiting {} ms before next poll...", DELAY_BETWEEN_POLLS_MS);
                try {
                    Thread.sleep(DELAY_BETWEEN_POLLS_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        logger.info("All polls complete. Unique events collected: {}", service.uniqueEventCount());

        // ── Step 3: Build leaderboard ─────────────────────────────────────────
        List<LeaderboardEntry> leaderboard = service.buildLeaderboard();
        int grandTotal = service.computeGrandTotal(leaderboard);

        logger.info("=== Final Leaderboard (sorted by score desc) ===");
        int rank = 1;
        for (LeaderboardEntry entry : leaderboard) {
            logger.info("  #{} | {} | Score: {}", rank++, entry.getParticipant(), entry.getTotalScore());
        }
        logger.info("Grand total score: {}", grandTotal);

        // ── Step 4: Submit ────────────────────────────────────────────────────
        try {
            SubmitRequest request = new SubmitRequest(REG_NO, leaderboard);
            SubmitResponse response = apiClient.submit(request);

            logger.info("=== Submit Response ===");
            logger.info("  isCorrect       : {}", response.isCorrect());
            logger.info("  isIdempotent    : {}", response.isIdempotent());
            logger.info("  submittedTotal  : {}", response.getSubmittedTotal());
            logger.info("  expectedTotal   : {}", response.getExpectedTotal());
            logger.info("  message         : {}", response.getMessage());

            if (response.isCorrect()) {
                logger.info("✅ SUCCESS — Leaderboard accepted!");
            } else {
                logger.warn("❌ INCORRECT — Submitted: {}, Expected: {}",
                        response.getSubmittedTotal(), response.getExpectedTotal());
            }

        } catch (Exception e) {
            logger.error("Submit failed: {}", e.getMessage(), e);
        }

        logger.info("=== Quiz Leaderboard System Finished ===");
    }
}