package com.luqman.ktmemorycopilot.knowledge.entity;

import com.luqman.ktmemorycopilot.knowledge.enums.AttachmentType;
import com.luqman.ktmemorycopilot.knowledge.enums.NoteStatus;
import com.luqman.ktmemorycopilot.knowledge.enums.SourceType;
import com.luqman.ktmemorycopilot.workspace.entity.Workspace;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KnowledgeNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    private Workspace workspace;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    private String cogneeItemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SourceType sourceType;

    /** NONE (plain text note), IMAGE, PDF, FILE (any other doc), or LINK. */
    @Enumerated(EnumType.STRING)
    @Builder.Default
    @Column(nullable = false)
    private AttachmentType attachmentType = AttachmentType.NONE;

    /** Relative path under the configured upload dir, e.g. "3/7-diagram.png". Null for NONE/LINK. */
    private String attachmentPath;

    /** Original filename as uploaded, shown back to the user. Null for NONE/LINK. */
    private String attachmentOriginalFilename;

    /** MIME type of the stored file, used when serving it back for download. */
    private String attachmentMimeType;

    /** The URL itself when attachmentType == LINK. */
    @Column(length = 2048)
    private String linkUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NoteStatus status;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();

        if (status == null) {
            status = NoteStatus.ACTIVE;
        }
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}