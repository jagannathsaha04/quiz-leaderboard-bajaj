package com.quiz.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quiz.model.PollResponse;
import com.quiz.model.SubmitRequest;
import com.quiz.model.SubmitResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * HTTP client for the Quiz Validator API.
 * Uses only standard Java (java.net.HttpURLConnection) — no external HTTP library required.
 */
public class QuizApiClient {

    private static final Logger logger = LoggerFactory.getLogger(QuizApiClient.class);

    private static final String BASE_URL = "https://devapigw.vidalhealthtpa.com/srm-quiz-task";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS    = 15_000;

    private final String regNo;
    private final ObjectMapper objectMapper;

    public QuizApiClient(String regNo) {
        this.regNo        = regNo;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Polls GET /quiz/messages?regNo={regNo}&poll={pollIndex}
     *
     * @param pollIndex 0–9
     * @return parsed PollResponse
     */
    public PollResponse poll(int pollIndex) throws IOException {
        String urlStr = BASE_URL + "/quiz/messages?regNo=" + regNo + "&poll=" + pollIndex;
        logger.info("→ GET {} (poll={})", urlStr, pollIndex);

        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setRequestProperty("Accept", "application/json");

        int status = conn.getResponseCode();
        logger.info("← HTTP {} for poll={}", status, pollIndex);

        if (status < 200 || status >= 300) {
            String errorBody = new String(conn.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
            throw new IOException("Poll " + pollIndex + " failed with HTTP " + status + ": " + errorBody);
        }

        byte[] responseBytes = conn.getInputStream().readAllBytes();
        String responseBody  = new String(responseBytes, StandardCharsets.UTF_8);
        logger.debug("Raw poll={} response: {}", pollIndex, responseBody);

        return objectMapper.readValue(responseBody, PollResponse.class);
    }

    /**
     * Submits POST /quiz/submit with the final leaderboard.
     *
     * @param request fully-built submit payload
     * @return parsed SubmitResponse
     */
    public SubmitResponse submit(SubmitRequest request) throws IOException {
        String urlStr     = BASE_URL + "/quiz/submit";
        String jsonPayload = objectMapper.writeValueAsString(request);

        logger.info("→ POST {} payload: {}", urlStr, jsonPayload);

        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "application/json");

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonPayload.getBytes(StandardCharsets.UTF_8));
        }

        int status = conn.getResponseCode();
        logger.info("← HTTP {} for submit", status);

        if (status < 200 || status >= 300) {
            String errorBody = new String(conn.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
            throw new IOException("Submit failed with HTTP " + status + ": " + errorBody);
        }

        byte[] responseBytes = conn.getInputStream().readAllBytes();
        String responseBody  = new String(responseBytes, StandardCharsets.UTF_8);
        logger.debug("Raw submit response: {}", responseBody);

        return objectMapper.readValue(responseBody, SubmitResponse.class);
    }
}
