package guru.springframework.springairagexpert.bootstrap;

import guru.springframework.springairagexpert.config.VectorStoreProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runs an ETL (Extract → Transform → Load) pipeline at application startup to
 * populate the vector store with document embeddings.
 *
 * <ul>
 *   <li><b>Extract</b>  – Apache Tika reads raw content from each configured resource.</li>
 *   <li><b>Transform</b> – A {@link TokenTextSplitter} breaks every document into
 *       smaller, overlapping token-based chunks that fit the embedding model's
 *       context window and improve retrieval precision.</li>
 *   <li><b>Load</b>     – Each chunk is embedded and upserted into the vector store.</li>
 * </ul>
 *
 * The pipeline is skipped when the vector store already contains data.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class LoadVectorStore implements CommandLineRunner {

    private final VectorStoreProperties vectorStoreProperties;
    private final VectorStore vectorStore;

    @Override
    public void run(String... args) {
        // Guard: skip the ETL pipeline if the store already contains relevant data
        List<Document> existing = vectorStore.similaritySearch(
                SearchRequest.builder().query("Sportsman").topK(1).build());

        if (!existing.isEmpty()) {
            log.info("Vector store already populated — skipping ETL pipeline.");
            return;
        }

        log.info("Vector store is empty. Starting ETL pipeline...");

        vectorStoreProperties.getDocumentsToLoad().forEach(resource -> {

            // ── EXTRACT ──────────────────────────────────────────────────────────────
            // Use Apache Tika to read raw text from the configured resource (PDF, DOCX,
            // HTML, …). Each resource produces one or more raw Document objects.
            log.info("[EXTRACT] Reading document from resource: '{}'", resource.getFilename());
            TikaDocumentReader reader = new TikaDocumentReader(resource);
            List<Document> rawDocs = reader.get();
            log.info("[EXTRACT] Extracted {} raw document(s) from '{}'", rawDocs.size(), resource.getFilename());

            // ── TRANSFORM ─────────────────────────────────────────────────────────────
            // Split each raw document into smaller, token-based chunks.  Smaller chunks
            // keep each unit of meaning within the embedding model's context window and
            // increase retrieval precision at query time.
            log.info("[TRANSFORM] Splitting {} raw document(s) into chunks...", rawDocs.size());
            TokenTextSplitter splitter = new TokenTextSplitter();
            List<Document> chunks = splitter.apply(rawDocs);
            log.info("[TRANSFORM] Produced {} chunk(s) from '{}'", chunks.size(), resource.getFilename());

            // ── LOAD ──────────────────────────────────────────────────────────────────
            // Embed every chunk and upsert it into the vector store so it is available
            // for similarity searches at query time.
            log.info("[LOAD] Adding {} chunk(s) to the vector store...", chunks.size());
            vectorStore.add(chunks);
            log.info("[LOAD] Successfully loaded {} chunk(s) from '{}'", chunks.size(), resource.getFilename());
        });

        log.info("ETL pipeline complete. All documents have been ingested into the vector store.");
    }
}