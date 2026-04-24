# Quiz Leaderboard System

> Bajaj Finserv Health | Java Qualifier | SRM Internship Assignment

A Java application that polls a quiz validator API 10 times, deduplicates event data, aggregates scores, and submits a correct leaderboard — exactly once.

---

## Problem Summary

The validator API simulates a quiz show where participants earn scores across rounds. The same event data may appear in multiple poll responses (duplicates). The goal is to:

1. Poll the API **10 times** (poll index 0–9) with a **5-second mandatory delay** between each call
2. **Deduplicate** events using the composite key `roundId + participant`
3. **Aggregate** scores per participant
4. **Submit** a sorted leaderboard exactly **once**

---

## Project Structure

```
quiz-leaderboard/
├── pom.xml
└── src/
    └── main/
        ├── java/com/quiz/
        │   ├── QuizLeaderboardApp.java       ← Entry point
        │   ├── client/
        │   │   └── QuizApiClient.java        ← HTTP client (GET poll + POST submit)
        │   ├── model/
        │   │   ├── QuizEvent.java            ← Single event with dedup key
        │   │   ├── PollResponse.java         ← Full poll API response
        │   │   ├── LeaderboardEntry.java     ← One participant's total score
        │   │   ├── SubmitRequest.java        ← POST body
        │   │   └── SubmitResponse.java       ← POST response
        │   └── service/
        │       └── LeaderboardService.java   ← Deduplication + aggregation logic
        └── resources/
            └── logback.xml                   ← Logging config
```

---

## How Deduplication Works

Each `QuizEvent` produces a **deduplication key**:

```
key = roundId + "::" + participant
```

Events are stored in a `LinkedHashMap<String, QuizEvent>`. If the key already exists, the event is silently ignored. This mirrors exactly how distributed systems handle at-least-once delivery:

```
Poll 0 → R1::Alice (score=10) → NEW     ✅
Poll 3 → R1::Alice (score=10) → DUPLICATE ❌ ignored
Final Alice total = 10  ✓
```

---

## Tech Stack

| Layer      | Technology                          |
|------------|-------------------------------------|
| Language   | Java 11                             |
| HTTP       | `java.net.HttpURLConnection` (stdlib) |
| JSON       | Jackson Databind 2.15               |
| Logging    | SLF4J + Logback                     |
| Build      | Apache Maven 3.x                    |

No Spring Boot or third-party HTTP client — keeps dependencies minimal.

---

## Prerequisites

- Java 11+
- Maven 3.6+

Verify:
```bash
java -version
mvn -version
```

---

## Configuration

Open `src/main/java/com/quiz/QuizLeaderboardApp.java` and update the registration number:

```java
private static final String REG_NO = "2024CS101";   // ← change this
```

---

## Build & Run

```bash
# 1. Clone the repo
git clone https://github.com/your-username/quiz-leaderboard.git
cd quiz-leaderboard

# 2. Build (compiles + copies dependencies to target/lib/)
mvn clean package

# 3. Run
java -jar target/quiz-leaderboard.jar
```

> ⏱️ The program takes approximately **45–50 seconds** to complete (10 polls × 5-second delay).

---

## Expected Console Output

```
09:00:00.123 [INFO ] QuizLeaderboardApp - === Quiz Leaderboard System Starting ===
09:00:00.124 [INFO ] QuizLeaderboardApp - Registration Number : 2024CS101
...
09:00:00.300 [INFO ] QuizApiClient      - → GET .../quiz/messages?regNo=2024CS101&poll=0
09:00:00.850 [INFO ] QuizApiClient      - ← HTTP 200 for poll=0
09:00:00.860 [INFO ] LeaderboardService - Poll 0 → 2 new event(s), 0 duplicate(s) ignored (total unique so far: 2)
09:00:05.870 [INFO ] QuizApiClient      - → GET .../quiz/messages?regNo=2024CS101&poll=1
...
09:00:46.000 [INFO ] QuizLeaderboardApp - === Final Leaderboard (sorted by score desc) ===
09:00:46.001 [INFO ] QuizLeaderboardApp -   #1 | Bob   | Score: 120
09:00:46.002 [INFO ] QuizLeaderboardApp -   #2 | Alice | Score: 100
09:00:46.003 [INFO ] QuizLeaderboardApp - Grand total score: 220
09:00:46.100 [INFO ] QuizLeaderboardApp - ✅ SUCCESS — Leaderboard accepted!
```

---

## Application Flow

```
main()
  │
  ├─ for poll in 0..9
  │    ├─ QuizApiClient.poll(i)        GET /quiz/messages?regNo=...&poll=i
  │    ├─ LeaderboardService.ingest()  deduplicate via roundId::participant key
  │    └─ Thread.sleep(5000)           mandatory 5-second delay
  │
  ├─ LeaderboardService.buildLeaderboard()   aggregate + sort descending
  ├─ LeaderboardService.computeGrandTotal()  sum all scores
  └─ QuizApiClient.submit()           POST /quiz/submit  (exactly once)
```

---

## Key Design Decisions

| Decision | Reason |
|----------|--------|
| `LinkedHashMap` for dedup store | O(1) lookup; preserves insertion order for debugging |
| Composite key `roundId::participant` | Matches the spec: "unique by roundId + participant" |
| Continue on poll error | Single failed poll shouldn't abort the entire run |
| Submit exactly once | Spec requirement; no retry loop on submit |
| Stdlib `HttpURLConnection` | No extra HTTP library needed; keeps the jar lean |

---

## Author

**Registration No:** 2024CS101  
**Assignment:** Bajaj Finserv Health | Java Qualifier | SRM — April 2024
