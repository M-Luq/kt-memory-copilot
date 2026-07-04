package com.luqman.ktmemorycopilot.knowledge.dto;

import com.luqman.ktmemorycopilot.knowledge.enums.NoteStatus;
import com.luqman.ktmemorycopilot.knowledge.enums.SourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateKnowledgeNoteRequest {

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Content is required")
    private String content;

    @NotNull(message = "Source type is required")
    private SourceType sourceType;

    @NotNull(message = "Status is required")
    private NoteStatus status;
}