package com.luqman.ktmemorycopilot.memory.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ImproveMemoryResponse {

    private Long workspaceId;
    private String status;
    private String detail;
}
