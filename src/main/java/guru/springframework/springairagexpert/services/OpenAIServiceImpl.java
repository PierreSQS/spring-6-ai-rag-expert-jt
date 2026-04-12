package guru.springframework.springairagexpert.services;

import guru.springframework.springairagexpert.model.Answer;
import guru.springframework.springairagexpert.model.Question;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Upgraded code to Spring AI 1.1.4
 * by Pierrot, 2026-04-09.
 */
@Slf4j
@Service
public class OpenAIServiceImpl implements OpenAIService {

    final ChatClient chatClient;
    final VectorStore vectorStore;

    @Value("classpath:/templates/rag-prompt-template.st")
    private Resource ragPromptTemplate;

    @Value("classpath:/templates/system-message.st")
    private Resource systemPromptTemplate;

    public OpenAIServiceImpl(ChatClient.Builder chatBuilder, VectorStore vectorStore) {
        this.chatClient = chatBuilder.defaultAdvisors(new SimpleLoggerAdvisor()).build();
        this.vectorStore = vectorStore;
    }

    @Override
    public Answer getAnswer(Question question) {
        // semantic search in the vector store using the user question, limited to 5 results
        List<Document> documents = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question.question()).topK(5).build());

        // extracts only the text payload from each returned Document
        // and collects into a List<String>
        List<String> contentList = documents.stream().map(Document::getText).toList();

        // Domain-specific instructions sent as the system role (system-message.st)
        // System Message
        Message systemMessage = new SystemPromptTemplate(systemPromptTemplate).createMessage();

        // User turn: injects the question and retrieved document chunks (rag-prompt-template.st)
        PromptTemplate userPromptTemplate = new PromptTemplate(ragPromptTemplate);

        // User Message with RAG Context
        Message userMessage = userPromptTemplate.createMessage(
                Map.of("input", question.question(), "documents", String.join("\n", contentList)));

        // Combine system and user messages into a single prompt
        Prompt prompt = new Prompt(List.of(systemMessage, userMessage));

        return chatClient
                .prompt(prompt)
                .call()
                .entity(Answer.class);
    }
}
