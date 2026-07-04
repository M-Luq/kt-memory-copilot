package com.luqman.ktmemorycopilot.memory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ExploreConnectionsRequest {

    @NotNull(message = "Workspace id is required")
    private Long workspaceId;

    @NotBlank(message = "Topic is required")
    private String topic;
}
