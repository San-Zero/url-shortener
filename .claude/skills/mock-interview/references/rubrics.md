# Interview Rubrics

Score each dimension 1–5. Calibration: **3 = passable at a mid-tier company, 4 = solid at a top-tier company, 5 = memorably strong (rare)**. Do not inflate scores to be encouraging — an honest 2 is more useful than a polite 4.

## System design

| Dimension | What a 4–5 looks like |
|---|---|
| Requirements & scoping | Clarifies functional and non-functional requirements, states explicit assumptions and scope cuts before designing anything |
| Estimation | Sensible back-of-envelope numbers (QPS, storage, bandwidth, connections) that actually influence later design choices |
| API & data model | Clean interface definitions, justified schema and indexing, deliberate consistency/availability choices |
| Architecture & deep dive | Coherent high-level design; can go genuinely deep on one component (caching, sharding, queueing, replication) with concrete mechanisms, not buzzwords |
| Tradeoff reasoning | Names the alternatives and articulates why not; absorbs injected constraint changes without collapsing |
| Communication & drive | Structures the session, thinks aloud, checks in with the interviewer, manages time |

## Behavioral

| Dimension | What a 4–5 looks like |
|---|---|
| Structure (STAR) | Situation and stakes clear within ~30 seconds; result explicit and tied back to the action |
| Specificity & impact | Real details and quantified outcomes; no generic claims that could describe anyone |
| Ownership | "I" where it was them, "we" where it was the team; owns failures without deflection |
| Reflection & growth | States what they would do differently, with evidence they actually changed behavior afterward |
| English delivery | Clear and concise; few fillers; technical vocabulary used precisely; recoverable when they lose a word |

## Coding

| Dimension | What a 4–5 looks like |
|---|---|
| Problem comprehension | Clarifies inputs, edge cases, and constraints before writing code |
| Correctness | Handles edge cases; works on the first or second run |
| Complexity | Accurate time/space analysis; discusses whether and how it could be improved |
| Code quality | Readable naming, sensible decomposition, idiomatic for the language |
| Testing & verification | Proposes own test cases including edge cases; traces through the code before declaring it done |
| Communication | Narrates approach and tradeoffs while coding, not in silence |
