package com.luqman.ktmemorycopilot.knowledge.dto;

import com.luqman.ktmemorycopilot.knowledge.enums.AttachmentType;
import com.luqman.ktmemorycopilot.knowledge.enums.NoteStatus;
import com.luqman.ktmemorycopilot.knowledge.enums.SourceType;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class KnowledgeNoteResponse {

    private Long id;
    private Long workspaceId;
    private String title;
    private String content;
    private String cogneeItemId;
    private SourceType sourceType;
    private NoteStatus status;

    private AttachmentType attachmentType;
    private String attachmentOriginalFilename;
    private String attachmentMimeType;
    /** Populated only when attachmentType != NONE/LINK - GET /api/notes/{id}/attachment */
    private String attachmentUrl;
    private String linkUrl;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
