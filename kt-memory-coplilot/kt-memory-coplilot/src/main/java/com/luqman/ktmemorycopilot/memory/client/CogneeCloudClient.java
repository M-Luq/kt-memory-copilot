package com.luqman.ktmemorycopilot.memory.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luqman.ktmemorycopilot.knowledge.entity.KnowledgeNote;
import com.luqman.ktmemorycopilot.knowledge.enums.AttachmentType;
import com.luqman.ktmemorycopilot.knowledge.service.FileStorageService;
import com.luqman.ktmemorycopilot.memory.config.CogneeProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Thin wrapper around the Cognee Cloud REST API (https://docs.cognee.ai/api-reference).
 * <p>
 * Cognee's agent-facing memory lifecycle is four operations, and this client covers
 * all four so every layer of the app (workspaces -> notes -> chat) can lean on
 * real Cognee memory rather than just our own MySQL rows:
 * <ul>
 *     <li>{@link #remember(KnowledgeNote)}       - POST /api/v1/remember (ingest + cognify a note)</li>
 *     <li>{@link #recall(Long, String)}          - POST /api/v1/recall  (Q&amp;A over the graph)</li>
 *     <li>{@link #recall(Long, String, String)}  - POST /api/v1/recall  (explicit search_type, e.g. TRIPLET_COMPLETION for graph relationships)</li>
 *     <li>{@link #improve(Long)}                 - POST /api/v1/improve (falls back to /api/v1/memify), enrich / re-weight the graph</li>
 *     <li>{@link #forget(Long, String)}           - POST /api/v1/forget  (delete a single note's memory)</li>
 *     <li>{@link #forgetDataset(Long)}            - POST /api/v1/forget  (delete an entire workspace dataset)</li>
 * </ul>
 * Every workspace gets its own Cognee dataset ("kt-workspace-{id}") so knowledge
 * from one team/project never leaks into another team's recall results.
 * <p>
 * Note: Cognee Cloud is an evolving API. If a response shape here doesn't match
 * what your account returns, check the interactive reference at
 * https://docs.cognee.ai/api-reference/introduction and adjust the parsing below.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CogneeCloudClient {

    private final CogneeProperties properties;
    private final ObjectMapper objectMapper;
    private final FileStorageService fileStorageService;

    private RestClient client() {
        return RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .defaultHeader("X-Api-Key", properties.getApiKey())
                .defaultHeader("X-Tenant-Id", properties.getTenantId())
                .build();
    }

    public String remember(KnowledgeNote note) {
        String datasetName = datasetName(note.getWorkspace().getId());
        AttachmentType attachmentType = note.getAttachmentType();

        Object fileResource;
        if (attachmentType == AttachmentType.IMAGE
                || attachmentType == AttachmentType.PDF
                || attachmentType == AttachmentType.FILE) {
            // Real attachment on disk (image/PDF/other doc) - hand Cognee the
            // actual bytes so it can extract knowledge from the file itself
            // (e.g. OCR/vision on an image, text extraction from a PDF)
            // rather than just our synthetic summary text.
            byte[] bytes = fileStorageService.readBytes(note.getAttachmentPath());
            String originalName = note.getAttachmentOriginalFilename() != null
                    ? note.getAttachmentOriginalFilename()
                    : "note-" + note.getId();
            fileResource = new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    return originalName;
                }
            };
        } else {
            // Plain text note, or a LINK attachment - fold the link into the
            // memory text itself since Cognee ingests text/files, not URLs.
            String linkLine = attachmentType == AttachmentType.LINK
                    ? "\nLink: " + note.getLinkUrl() + "\n"
                    : "";

            String memoryText = """
                Title: %s

                Source Type: %s
                %s
                Content:
                %s
                """.formatted(
                    note.getTitle(),
                    note.getSourceType(),
                    linkLine,
                    note.getContent()
            );

            fileResource = new ByteArrayResource(
                    memoryText.getBytes(StandardCharsets.UTF_8)
            ) {
                @Override
                public String getFilename() {
                    return "note-" + note.getId() + ".txt";
                }
            };
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("datasetName", datasetName);
        body.add("run_in_background", "false");
        body.add("data", fileResource);

        String response = client().post()
                .uri("/api/v1/remember")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(String.class);

        log.info("Cognee remember response for dataset {}: {}", datasetName, response);

        try {
            JsonNode root = objectMapper.readTree(response);
            return root.get("items").get(0).get("id").asText();
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse Cognee remember response", e);
        }
    }

    /**
     * Natural-language Q&amp;A over a workspace's memory (chat-style "Ask Memory").
     */
    public String recall(Long workspaceId, String question) {
        return recall(workspaceId, question, "GRAPH_COMPLETION");
    }

    /**
     * Runs a Cognee recall with an explicit search_type. GRAPH_COMPLETION gives a
     * conversational answer; TRIPLET_COMPLETION surfaces the underlying
     * entity/relationship triples Cognee has extracted, which is what powers the
     * "Explore Connections" feature in the Knowledge Graph view.
     * <p>
     * {@code search_type} must be one of Cognee's actual {@code SearchType} enum
     * values (see https://docs.cognee.ai/python-api/search-type) - "INSIGHTS" is
     * NOT one of them and will 422. If the requested search_type is rejected or
     * unsupported on this Cognee instance, we automatically retry with the
     * always-available GRAPH_COMPLETION rather than failing the whole request.
     * If Cognee 404s with "Recall prerequisites not met" (no cognified graph
     * yet for this dataset - e.g. a brand-new workspace, or a note that's still
     * being indexed), we return a friendly message instead of an error.
     */
    public String recall(Long workspaceId, String question, String searchType) {
        String datasetName = datasetName(workspaceId);

        try {
            return extractRawContent(callRecall(datasetName, question, searchType));
        } catch (HttpClientErrorException.NotFound notFound) {
            // Cognee returns this specific 404 when a dataset has no cognified
            // graph yet - either it's a brand-new workspace with no notes, or
            // the most recent remember() hasn't finished indexing on Cognee's
            // side yet. No search_type will succeed until that's done, so we
            // return a friendly, actionable message instead of a raw error.
            log.warn("Cognee recall 404 for dataset {} ({}): {}", datasetName, searchType,
                    notFound.getResponseBodyAsString());
            return "This workspace doesn't have any indexed knowledge yet. Add a KT note, " +
                    "give Cognee a few seconds to finish processing it, then try again.";
        } catch (HttpClientErrorException.UnprocessableEntity | HttpClientErrorException.BadRequest e) {
            if (!"GRAPH_COMPLETION".equals(searchType)) {
                log.warn("Cognee rejected search_type={} ({}) - falling back to GRAPH_COMPLETION",
                        searchType, e.getMessage());
                return recall(workspaceId, question, "GRAPH_COMPLETION");
            }
            throw e;
        }
    }

    private String callRecall(String datasetName, String question, String searchType) {
        String response = client().post()
                .uri("/api/v1/recall")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "query", question,
                        "search_type", searchType,
                        "datasets", List.of(datasetName)
                ))
                .retrieve()
                .body(String.class);

        log.info("Cognee recall ({}) response for dataset {}: {}", searchType, datasetName, response);
        return response;
    }

    /**
     * Best-effort extraction of whatever content Cognee actually returned, in
     * whatever shape it came back in. This is intentionally permissive because
     * Cognee's response shape differs by search_type: GRAPH_COMPLETION usually
     * returns a single natural-language "text" field, while INSIGHTS (and some
     * evolving Cognee Cloud versions) can return an array of structured
     * entity/relationship objects with no "text" field at all.
     * <p>
     * The caller is expected to hand this raw content to {@code GroqClient} for
     * final natural-language formatting rather than showing it to the user
     * as-is, since it may still be structured JSON at this point.
     */
    private String extractRawContent(String response) {
        try {
            JsonNode root = objectMapper.readTree(response);

            if (root.isArray()) {
                if (root.isEmpty()) {
                    return "No relevant knowledge found yet. Add a few KT notes and try again.";
                }
                // Join every element's "text" field (if present) or, failing
                // that, its raw JSON - some search types return several
                // partial results rather than one.
                StringBuilder combined = new StringBuilder();
                for (JsonNode item : root) {
                    String piece = item.has("text") ? item.get("text").asText() : item.toString();
                    if (!piece.isBlank()) {
                        if (!combined.isEmpty()) {
                            combined.append("\n\n");
                        }
                        combined.append(piece);
                    }
                }
                return combined.isEmpty()
                        ? "No relevant knowledge found yet. Add a few KT notes and try again."
                        : combined.toString();
            }

            if (root.has("text")) {
                return root.get("text").asText();
            }

            if (root.has("result")) {
                return root.get("result").toString();
            }

            // Unknown-but-non-empty shape - hand back the raw JSON so nothing
            // is silently swallowed; GroqClient will still turn it into prose.
            return root.toString();
        } catch (Exception e) {
            return "Unable to recall knowledge: " + e.getMessage();
        }
    }

    /**
     * Runs Cognee's post-ingestion enrichment step (improve/memify) for a
     * workspace's dataset - re-weights the graph and prunes stale connections
     * based on everything remembered so far.
     * <p>
     * Cognee documents {@code /api/v1/improve} as a "memory-oriented alias" for
     * the older {@code /api/v1/memify} endpoint, but not every Cognee Cloud
     * tenant has the newer alias deployed yet - if {@code /improve} 404s, we
     * transparently retry against {@code /memify}, which accepts the exact
     * same payload and performs the same enrichment.
     */
    public String improve(Long workspaceId) {
        String datasetName = datasetName(workspaceId);
        Map<String, Object> body = Map.of("datasetName", datasetName);

        try {
            return summarize("improve", datasetName, callImprove("/api/v1/improve", datasetName, body));
        } catch (HttpClientErrorException.NotFound notFoundOnImprove) {
            log.warn("/api/v1/improve returned 404 for this Cognee tenant - falling back to " +
                    "/api/v1/memify (same payload, same enrichment).");
            try {
                return summarize("memify", datasetName, callImprove("/api/v1/memify", datasetName, body));
            } catch (HttpClientErrorException.NotFound notFoundOnMemify) {
                // Neither alias is deployed on this tenant/plan. Rather than
                // surfacing a raw 404 to the UI, fall back one more step to
                // /api/v1/cognify, which every Cognee tenant has (it's the
                // base pipeline both improve/memify are built on top of).
                // Re-running cognify on the same dataset re-processes all
                // notes and refreshes the graph. It is NOT the same as true
                // memify enrichment (no enrichment tasks run), so callers
                // are told which path actually executed.
                log.warn("/api/v1/memify also returned 404 for this Cognee tenant - falling back " +
                        "to /api/v1/cognify to refresh the graph instead.");
                try {
                    String response = callImprove("/api/v1/cognify", datasetName, Map.of("datasets", List.of(datasetName)));
                    return summarize("cognify", datasetName, response);
                } catch (Exception cognifyFailure) {
                    log.error("Improve fallback chain exhausted (improve -> memify -> cognify) for " +
                            "dataset {}", datasetName, cognifyFailure);
                    throw new RuntimeException(
                            "Memory enrichment isn't available on this Cognee tenant yet " +
                            "(improve, memify, and cognify all failed). Check COGNEE_BASE_URL, " +
                            "the API key's plan/permissions, and that dataset '" + datasetName +
                            "' has at least one remembered note.", cognifyFailure);
                }
            }
        }
    }

    private String callImprove(String uri, String datasetName, Map<String, Object> body) {
        String response = client().post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        log.info("Cognee {} response for dataset {}: {}", uri, datasetName, response);
        return response;
    }

    /**
     * Turns whatever raw pipeline JSON Cognee returned into one short, honest
     * sentence for the UI instead of dumping the payload. Also names which
     * endpoint actually ran, since /cognify succeeding is a fallback, not
     * real memify enrichment, and the person clicking the button should know
     * the difference.
     */
    private String summarize(String whichEndpoint, String datasetName, String rawJson) {
        String status = "completed";
        int dataItemCount = 0;

        try {
            JsonNode root = objectMapper.readTree(rawJson);
            java.util.Iterator<JsonNode> runs = root.elements();
            while (runs.hasNext()) {
                JsonNode run = runs.next();
                if (run.has("status")) {
                    status = run.get("status").asText(status);
                }
                if (run.has("data_ingestion_info") && run.get("data_ingestion_info").isArray()) {
                    dataItemCount += run.get("data_ingestion_info").size();
                } else if (run.has("data_id")) {
                    dataItemCount += 1;
                }
            }
        } catch (Exception parseFailure) {
            log.warn("Could not parse {} response for dataset {} into a summary, returning raw text",
                    whichEndpoint, datasetName, parseFailure);
            return rawJson;
        }

        String humanStatus = status.toLowerCase().contains("complet") ? "completed successfully" : status;

        return switch (whichEndpoint) {
            case "improve", "memify" -> "Memory enrichment " + humanStatus + " for \"" + datasetName + "\".";
            default -> "\"" + datasetName + "\" doesn't support memify/improve yet on this Cognee tenant, " +
                    "so the graph was refreshed via /cognify instead (" + humanStatus + ", " +
                    dataItemCount + " item(s) reprocessed). This re-runs entity extraction but skips " +
                    "true enrichment tasks - ask your Cognee plan/tenant admin about enabling memify.";
        };
    }

    public void forget(Long workspaceId, String cogneeItemId) {
        String datasetName = datasetName(workspaceId);

        String response = client().post()
                .uri("/api/v1/forget")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "dataId", cogneeItemId,
                        "dataset", datasetName,
                        "everything", false,
                        "memoryOnly", false
                ))
                .retrieve()
                .body(String.class);

        log.info("Cognee forget response for note in dataset {}: {}", datasetName, response);
    }

    /**
     * Deletes an entire workspace's Cognee dataset - used when a workspace itself
     * is deleted, so we don't leave orphaned memory behind in Cognee Cloud.
     */
    public void forgetDataset(Long workspaceId) {
        String datasetName = datasetName(workspaceId);

        String response = client().post()
                .uri("/api/v1/forget")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "dataset", datasetName,
                        "everything", true,
                        "memoryOnly", false
                ))
                .retrieve()
                .body(String.class);

        log.info("Cognee forget-dataset response for dataset {}: {}", datasetName, response);
    }

    public String datasetName(Long workspaceId) {
        return "kt-workspace-" + workspaceId;
    }
}
