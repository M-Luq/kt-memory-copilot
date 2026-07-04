package com.luqman.ktmemorycopilot.memory.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ExploreConnectionsResponse {

    private Long workspaceId;
    private String topic;
    private String insight;
}
