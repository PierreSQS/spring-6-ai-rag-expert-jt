# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a Spring Boot 3.5 / Spring AI 1.1.4 application that demonstrates a **Retrieval-Augmented Generation (RAG)** pipeline. The domain is towing recommendations: given a user's question about which truck can tow a specific boat, the app retrieves relevant document chunks from a Qdrant vector store and feeds them to OpenAI GPT to generate a grounded answer.

## Commands

### Build
```bash
./mvnw clean package -DskipTests
```

### Run
```bash
# Requires OPENAI_API_KEY and a running Qdrant instance (see Infrastructure below)
./mvnw spring-boot:run -DOPENAI_API_KEY=<your-key>
```

### Test
```bash
# Run all tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=SpringAiRagExpertApplicationTests
```

### Infrastructure (Qdrant via Docker Compose)
Spring Boot Docker Compose support is included — the app auto-starts Qdrant on `docker-compose.yml` when running locally. To manage it manually:
```bash
docker compose up -d      # start Qdrant
docker compose down       # stop Qdrant
```
Qdrant UI: http://localhost:6333/dashboard  
gRPC port: 6334  
Persistent data is stored in `./qdrant_data/`.

**`docker-compose.yml` highlights:**
- Runs `qdrant/qdrant:latest` with `restart: always` — survives crashes automatically
- Exposes port `6333` (REST/UI) and `6334` (gRPC, used by Spring AI)
- Mounts `./qdrant_data/` for persistent vector storage across restarts — add it to `.gitignore`
- Contains a `configs` block (`log_level: INFO`) that is declared but not yet mounted into the service

## Architecture

### RAG Pipeline Flow
1. **Startup ETL** (`LoadVectorStore` — `CommandLineRunner`):
   - Reads documents via Apache Tika (`TikaDocumentReader`) from classpath and URLs configured under `sfg.aiapp.documentsToLoad`
   - Splits them into token-based chunks with `TokenTextSplitter`
   - Embeds and upserts chunks into Qdrant; skips if the store is already populated (guard query for "Sportsman")

2. **Query Flow** (`POST /ask`):
   - `QuestionController` → `OpenAIServiceImpl.getAnswer()`
   - Performs a top-5 similarity search against Qdrant
   - Builds a two-message `Prompt`: system role from `system-message.st`, user role from `rag-prompt-template.st` (injects `{input}` and `{documents}`)
   - Calls OpenAI via `ChatClient` (with `SimpleLoggerAdvisor` for request/response logging)
   - Returns deserialized `Answer` record

### Key Components

| Component | Location | Purpose |
|---|---|---|
| `OpenAIServiceImpl` | `services/` | Orchestrates vector search + prompt construction + LLM call |
| `LoadVectorStore` | `bootstrap/` | ETL pipeline run at startup |
| `VectorStoreProperties` | `config/` | Binds `sfg.aiapp.*` config (documents list, store path) |
| `QuestionController` | `controllers/` | Single `POST /ask` endpoint |
| `rag-prompt-template.st` | `resources/templates/` | User-turn prompt template with `{input}` and `{documents}` placeholders |
| `system-message.st` | `resources/templates/` | System-role instructions: towing eligibility rules and selection algorithm |

### Configuration
- OpenAI API key: pass as env var `OPENAI_API_KEY` or `-DOPENAI_API_KEY=...`
- Embedding model: `text-embedding-3-small`
- Chat model: `gpt-5.4-nano` (configured in `application.yaml`)
- Qdrant collection: `jt-vectore-store` (note: intentional typo in config)
- Documents to load: configured in `application.yaml` under `sfg.aiapp.documentsToLoad`

### Prompt Templates (StringTemplate `.st` files)
- **`system-message.st`**: encodes the business logic (use boat tested weight, filter ineligible trucks, pick cheapest eligible)
- **`rag-prompt-template.st`**: injects retrieved document text alongside the user's question for grounded answering