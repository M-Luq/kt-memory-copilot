package com.luqman.ktmemorycopilot.memory.service;

import com.luqman.ktmemorycopilot.knowledge.entity.KnowledgeNote;

public interface MemoryService {

    String remember(KnowledgeNote note);

    String recall(Long workspaceId, String question);

    /**
     * Graph-reasoning lookup (Cognee INSIGHTS search) for a specific topic, e.g.
     * a note's title, used to power "Explore Connections" in the Knowledge Graph view.
     */
    String exploreConnections(Long workspaceId, String topic);

    void forget(Long workspaceId, String cogneeItemId);

    /**
     * Deletes an entire workspace's memory dataset from Cognee.
     */
    void forgetWorkspace(Long workspaceId);

    /**
     * Runs Cognee's improve/memify enrichment step over a workspace's memory.
     */
    String improve(Long workspaceId);

}
