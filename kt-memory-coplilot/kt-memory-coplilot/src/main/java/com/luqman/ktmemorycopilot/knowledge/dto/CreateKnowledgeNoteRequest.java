package com.luqman.ktmemorycopilot.knowledge.dto;

import com.luqman.ktmemorycopilot.knowledge.enums.SourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

/**
 * Bound as multipart/form-data now (not JSON) so a note can optionally carry
 * a file attachment alongside its text fields. "content" can be blank when a
 * file or link is attached - the note's meaning may live entirely in the
 * attachment - but at least one of content/file/linkUrl must be present
 * (validated in KnowledgeNoteService, since that spans multiple fields).
 */
@Getter
@Setter
public class CreateKnowledgeNoteRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String content;

    @NotNull(message = "Source type is required")
    private SourceType sourceType;

    /** Optional file attachment - image, PDF, or any other document. */
    private MultipartFile file;

    /** Optional link instead of (or alongside) a file. */
    private String linkUrl;
}
