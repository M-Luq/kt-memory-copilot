package com.luqman.ktmemorycopilot.memory.controller;

import com.luqman.ktmemorycopilot.memory.dto.AskMemoryRequest;
import com.luqman.ktmemorycopilot.memory.dto.AskMemoryResponse;
import com.luqman.ktmemorycopilot.memory.dto.ExploreConnectionsRequest;
import com.luqman.ktmemorycopilot.memory.dto.ExploreConnectionsResponse;
import com.luqman.ktmemorycopilot.memory.dto.ImproveMemoryResponse;
import com.luqman.ktmemorycopilot.memory.service.MemoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/memory")
@RequiredArgsConstructor
public class MemoryController {

    private final MemoryService memoryService;

    /**
     * Chat-style "Ask Memory": Cognee GRAPH_COMPLETION recall over a workspace's dataset.
     */
    @PostMapping("/ask")
    public AskMemoryResponse askMemory(@Valid @RequestBody AskMemoryRequest request) {

        String answer = memoryService.recall(
                request.getWorkspaceId(),
                request.getQuestion()
        );

        return AskMemoryResponse.builder()
                .workspaceId(request.getWorkspaceId())
                .question(request.getQuestion())
                .answer(answer)
                .build();
    }

    /**
     * "Explore Connections" in the Knowledge Graph view: Cognee INSIGHTS recall for
     * a specific topic (usually a note title), surfacing what Cognee's graph knows
     * about how that topic connects to the rest of the workspace's memory.
     */
    @PostMapping("/explore")
    public ExploreConnectionsResponse exploreConnections(@Valid @RequestBody ExploreConnectionsRequest request) {

        String insight = memoryService.exploreConnections(
                request.getWorkspaceId(),
                request.getTopic()
        );

        return ExploreConnectionsResponse.builder()
                .workspaceId(request.getWorkspaceId())
                .topic(request.getTopic())
                .insight(insight)
                .build();
    }

    /**
     * Runs Cognee's improve/memify enrichment step over a workspace's memory -
     * re-weights the knowledge graph based on everything remembered so far.
     */
    @PostMapping("/{workspaceId}/improve")
    public ImproveMemoryResponse improveMemory(@PathVariable Long workspaceId) {
        try {
            String detail = memoryService.improve(workspaceId);
            return ImproveMemoryResponse.builder()
                    .workspaceId(workspaceId)
                    .status("OK")
                    .detail(detail)
                    .build();
        } catch (Exception e) {
            return ImproveMemoryResponse.builder()
                    .workspaceId(workspaceId)
                    .status("FAILED")
                    .detail(e.getMessage())
                    .build();
        }
    }
}
