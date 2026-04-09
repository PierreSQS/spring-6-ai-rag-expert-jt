package guru.springframework.springairagexpert.bootstrap;

import guru.springframework.springairagexpert.config.VectorStoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Loads configured document resources into the Milvus vector store at startup,
 * but only if the store does not already contain data.
 */
@Slf4j
@Component
public class LoadVectorStore implements CommandLineRunner {

    private final VectorStoreProperties vectorStoreProperties;
    private final VectorStore vectorStore;

    public LoadVectorStore(VectorStoreProperties vectorStoreProperties, VectorStore vectorStore) {
        this.vectorStoreProperties = vectorStoreProperties;
        this.vectorStore = vectorStore;
    }

    @Override
    public void run(String... args) {
        // Guard: skip loading if the store already contains relevant data
        List<Document> existing = vectorStore.similaritySearch(
                SearchRequest.builder().query("Sportsman").topK(1).build());

        if (!existing.isEmpty()) {
            log.debug("Vector store already populated — skipping document load.");
            return;
        }

        log.debug("Vector store is empty. Starting document ingestion...");

        // Read each configured resource with Tika and add its documents to the vector store
        vectorStoreProperties.getDocumentsToLoad().forEach(resource -> {
            TikaDocumentReader reader = new TikaDocumentReader(resource);
            List<Document> docs = reader.get();
            log.debug("Adding {} document(s) from resource: {}", docs.size(), resource.getFilename());
            vectorStore.add(docs);
        });

        log.debug("Document ingestion complete.");
    }
}