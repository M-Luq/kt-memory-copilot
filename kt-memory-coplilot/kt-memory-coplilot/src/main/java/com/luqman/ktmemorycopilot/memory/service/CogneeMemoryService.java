package com.luqman.ktmemorycopilot.memory.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luqman.ktmemorycopilot.knowledge.entity.KnowledgeNote;
import com.luqman.ktmemorycopilot.memory.client.CogneeCloudClient;
import com.luqman.ktmemorycopilot.memory.client.GroqClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Iterator;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class CogneeMemoryService implements MemoryService {

    private final CogneeCloudClient cogneeCloudClient;
    private final GroqClient groqClient;
    private final ObjectMapper objectMapper;

    private static final String ASK_SYSTEM_PROMPT = """
            You are a helpful teammate answering a question using a team's knowledge-transfer \
            notes. You will be given raw output retrieved from a knowledge graph (Cognee) - it \
            may already be prose, or it may be structured/JSON-like data describing entities and \
            relationships. Rewrite it as a clear, concise, natural-language answer to the \
            question below. Only use information present in the provided context - if the \
            context doesn't answer the question, say so plainly instead of guessing. Never \
            mention JSON, Cognee, or that you were given raw data; just answer like a helpful, \
            direct colleague.""";

    private static final String EXPLORE_SYSTEM_PROMPT = """
            You are explaining a knowledge graph to an engineer. You'll be given raw INSIGHTS \
            output from Cognee describing entities and relationships for a given topic, often as \
            JSON. Rewrite it as 2-5 short, natural-language sentences describing what the topic \
            connects to in this workspace's memory and why it matters - as if you were verbally \
            walking a teammate through the graph. If there isn't enough information, say so \
            plainly. Never mention JSON, Cognee, or raw data explicitly.""";

    @Override
    public String remember(KnowledgeNote note) {
        return cogneeCloudClient.remember(note);
    }

    @Override
    public String recall(Long workspaceId, String question) {
        String raw = cogneeCloudClient.recall(workspaceId, question);
        String userPrompt = "Question: " + question + "\n\nRetrieved context:\n" + raw;
        return groqClient.toNaturalLanguage(ASK_SYSTEM_PROMPT, userPrompt, raw);
    }

    @Override
    public String exploreConnections(Long workspaceId, String topic) {
        String question = "What do we know about \"" + topic + "\" and what else in this " +
                "workspace's memory is connected to it?";
        String raw = cogneeCloudClient.recall(workspaceId, question, "GRAPH_COMPLETION");
        String userPrompt = "Topic: " + topic + "\n\nRaw graph data:\n" + raw;
        return groqClient.toNaturalLanguage(EXPLORE_SYSTEM_PROMPT, userPrompt, raw);
    }

    @Override
    public void forget(Long workspaceId, String cogneeItemId) {
        cogneeCloudClient.forget(workspaceId, cogneeItemId);
    }

    @Override
    public void forgetWorkspace(Long workspaceId) {
        cogneeCloudClient.forgetDataset(workspaceId);
    }

    @Override
    public String improve(Long workspaceId) {
        String raw = cogneeCloudClient.improve(workspaceId);
        return summarizeImproveResponse(raw);
    }

    /**
     * Cognee's improve/memify/cognify response is a map keyed by dataset id,
     * each value carrying a pipeline status and a list of per-item ingestion
     * results. That's useful for debugging (see it in the logs) but not
     * something to dump raw in the UI - this pulls out a one-line summary
     * instead: how many items were processed and whether the pipeline
     * actually ran or was already up to date.
     */
    private String summarizeImproveResponse(String raw) {
        try {
            JsonNode root = objectMapper.readTree(raw);
            if (!root.isObject() || root.isEmpty()) {
                return "Memory enriched.";
            }

            int itemCount = 0;
            boolean anyNewWork = false;
            String datasetName = null;

            Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                JsonNode datasetResult = entry.getValue();

                if (datasetName == null && datasetResult.has("dataset_name")) {
                    datasetName = datasetResult.get("dataset_name").asText();
                }

                String status = datasetResult.path("status").asText("");
                if ("PipelineRunCompleted".equals(status)) {
                    anyNewWork = true;
                }

                JsonNode ingestionInfo = datasetResult.get("data_ingestion_info");
                if (ingestionInfo != null && ingestionInfo.isArray()) {
                    itemCount += ingestionInfo.size();
                }
            }

            String scope = datasetName != null ? " for " + datasetName : "";
            if (itemCount == 0) {
                return "Memory enriched" + scope + ".";
            }
            return "Memory enriched" + scope + " - " + itemCount + " item" + (itemCount == 1 ? "" : "s") +
                    " processed" + (anyNewWork ? "." : " (already up to date).");
        } catch (Exception e) {
            log.warn("Could not summarize improve response, showing generic message: {}", e.getMessage());
            return "Memory enriched.";
        }
    }
}
