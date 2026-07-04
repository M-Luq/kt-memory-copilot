package com.luqman.ktmemorycopilot.workspace.dto;

import com.luqman.ktmemorycopilot.workspace.enums.WorkspaceStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class WorkspaceResponse {

    private Long id;
    private String name;
    private String description;
    private WorkspaceStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}