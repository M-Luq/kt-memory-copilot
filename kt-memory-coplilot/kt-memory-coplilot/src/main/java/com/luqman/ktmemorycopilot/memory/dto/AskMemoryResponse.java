package com.luqman.ktmemorycopilot.memory.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AskMemoryResponse {

    private Long workspaceId;
    private String question;
    private String answer;
}