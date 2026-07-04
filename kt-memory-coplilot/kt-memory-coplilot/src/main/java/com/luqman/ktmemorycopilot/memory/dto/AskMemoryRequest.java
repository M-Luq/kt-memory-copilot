package com.luqman.ktmemorycopilot.memory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AskMemoryRequest {

    @NotNull(message = "Workspace id is required")
    private Long workspaceId;

    @NotBlank(message = "Question is required")
    private String question;
}