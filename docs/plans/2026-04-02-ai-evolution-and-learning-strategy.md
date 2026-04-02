# AI Evolution & Self-Learning Strategy — Roadmap

**Date:** 2026-04-02
**Status:** Design / Roadmap (Future Phase)
**Goal:** Transform the SafraLogic AI from a static regulatory/technical lookup agent into a self-improving "Specialist Agent" that learns from user feedback and field experience.

---

## 🚀 Vision

Moving beyond the current **Search-and-Report** architecture into a **Learn-and-Adapt** system. The agent should not only know what the MAPA and Embrapa say, but also what the local agronomists have corrected or suggested in previous interactions.

---

## 🧠 Core Learning Strategies

### 1. Human-in-the-Loop: Feedback-to-Knowledge (RAG Dinâmico)
Implement a mechanism where users (especially Senior Agronomists) can correct or enhance an AI response.

- **The Tool:** `FeedbackTools.java` (Proposed).
- **The Workflow:** 
    1. User marks a response as "Incorrect" or "Incomplete" and provides the correct version/missing detail.
    2. The AI converts this correction into an **Embedding**.
    3. The correction is stored in a **Vector Store** (e.g., PGVector, Redis, or Pinecone).
- **The Learning:** Every new query first checks this "Local Knowledge Base" via a `RetrievalAugmentationAdvisor` before consulting official sources.

### 2. Self-Improving RAG (Evaluator-Optimizer)
Utilize the **Evaluator-Optimizer Workflow** to refine answers before they reach the user.

- **The Logic:**
    1. **Generator:** Proposes a recommendation based on official data.
    2. **Evaluator:** Compares the proposal against "Common Errors" or "User Preferences" stored in the vector database.
    3. **Optimizer:** If a conflict is found (e.g., "This dose is too high for this soil type based on previous user feedback"), the agent adjusts the response.
- **Spring AI Integration:** Use a custom `CallAdvisor` implementation to intercept and re-evaluate responses recursively.

### 3. Advanced Contextual Memory (Long-Term Memory)
Transition from session-based memory to persistent, multi-session memory.

- **Isolation Level:** Memory should be partitioned by `userId`, `farmId`, and `region`.
- **Retrieval:** Use `MessageChatMemoryAdvisor` with a persistent `ChatMemory` repository (MongoDB or JDBC).
- **The Intelligence:** The agent will be able to say: *"Since you mentioned high humidity last week in Field 04, I recommend adjusting the application window for today..."*

### 4. LLM-as-a-Judge (Recursive Correction)
Implement a supervisor agent that monitors the interaction quality.

- **Function:** Analyzes logs once a day to identify patterns where the user had to correct the AI.
- **Outcome:** Automatically suggests "Instruction Updates" (System Prompt refinements) to the developers to patch the behavior permanently.

---

## 🛠️ Infrastructure Requirements (Next Steps)

1. **Vector Database:** Deploy **PGVector** (PostgreSQL extension) for storing embeddings of user corrections.
2. **Embedding Model:** Integration with `text-embedding-3-small` (OpenAI) or `voyage-3` (Voyage AI).
3. **UI Feedback UI:** Add a "Sugerir Correção" (Suggest Correction) button on every AI response.
4. **Knowledge Approval Workflow:** A dashboard for senior admins to approve "Learned Lessons" before they become part of the general RAG context.

---

## 📚 Technical References (Spring AI)

- **RetrievalAugmentationAdvisor:** For automated context injection from vector stores.
- **Recursive Advisors:** For self-refinement loops (`CallAdvisor`).
- **EvaluatorOptimizerWorkflow:** For iterative solution improvement.

---
*Documento estratégico para a evolução contínua da inteligência artificial do SafraLogic Backend.*
