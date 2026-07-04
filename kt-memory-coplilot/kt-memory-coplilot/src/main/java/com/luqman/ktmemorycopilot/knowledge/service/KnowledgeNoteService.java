package com.luqman.ktmemorycopilot.knowledge.service;

import com.luqman.ktmemorycopilot.common.exception.ResourceNotFoundException;
import com.luqman.ktmemorycopilot.knowledge.dto.CreateKnowledgeNoteRequest;
import com.luqman.ktmemorycopilot.knowledge.dto.KnowledgeNoteResponse;
import com.luqman.ktmemorycopilot.knowledge.dto.UpdateKnowledgeNoteRequest;
import com.luqman.ktmemorycopilot.knowledge.entity.KnowledgeNote;
import com.luqman.ktmemorycopilot.knowledge.enums.AttachmentType;
import com.luqman.ktmemorycopilot.knowledge.enums.NoteStatus;
import com.luqman.ktmemorycopilot.knowledge.repository.KnowledgeNoteRepository;
import com.luqman.ktmemorycopilot.memory.service.MemoryService;
import com.luqman.ktmemorycopilot.workspace.entity.Workspace;
import com.luqman.ktmemorycopilot.workspace.repository.WorkspaceRepository;
import org.springframework.core.io.Resource;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeNoteService {

    private final KnowledgeNoteRepository knowledgeNoteRepository;
    private final WorkspaceRepository workspaceRepository;
    private final MemoryService memoryService;
    private final FileStorageService fileStorageService;

    /** What the controller hands back to serve a stored attachment. */
    public record AttachmentDownload(Resource resource, String mimeType, String filename) {}

    @Transactional
    public KnowledgeNoteResponse createNote(Long workspaceId, CreateKnowledgeNoteRequest request) {
        Workspace workspace = findWorkspace(workspaceId);

        MultipartFile file = request.getFile();
        boolean hasFile = file != null && !file.isEmpty();
        boolean hasLink = request.getLinkUrl() != null && !request.getLinkUrl().isBlank();
        boolean hasContent = request.getContent() != null && !request.getContent().isBlank();

        if (!hasFile && !hasLink && !hasContent) {
            throw new IllegalArgumentException(
                    "A note needs content, a file attachment, or a link - all three are empty.");
        }

        KnowledgeNote.KnowledgeNoteBuilder builder = KnowledgeNote.builder()
                .workspace(workspace)
                .title(request.getTitle())
                .content(request.getContent() == null ? "" : request.getContent())
                .sourceType(request.getSourceType())
                .status(NoteStatus.ACTIVE);

        if (hasFile) {
            String relativePath = fileStorageService.store(workspaceId, file);
            builder.attachmentType(resolveAttachmentType(file.getContentType()))
                    .attachmentPath(relativePath)
                    .attachmentOriginalFilename(file.getOriginalFilename())
                    .attachmentMimeType(file.getContentType());
        } else if (hasLink) {
            builder.attachmentType(AttachmentType.LINK)
                    .linkUrl(request.getLinkUrl());
        }

        KnowledgeNote note = builder.build();
        KnowledgeNote savedNote = knowledgeNoteRepository.save(note);

        try {
            String cogneeItemId = memoryService.remember(savedNote);
            savedNote.setCogneeItemId(cogneeItemId);
        } catch (Exception e) {
            log.warn("Cognee remember failed for note {}: {}", savedNote.getId(), e.getMessage());
        }

        return mapToResponse(savedNote);
    }

    /** Serves a note's stored file attachment (images/PDFs/other docs only - not links). */
    @Transactional(readOnly = true)
    public AttachmentDownload getAttachment(Long noteId) {
        KnowledgeNote note = findNote(noteId);

        if (note.getAttachmentType() == null
                || note.getAttachmentType() == AttachmentType.NONE
                || note.getAttachmentType() == AttachmentType.LINK
                || note.getAttachmentPath() == null) {
            throw new ResourceNotFoundException("Note " + noteId + " has no downloadable attachment");
        }

        Resource resource = fileStorageService.loadAsResource(note.getAttachmentPath());
        String mimeType = note.getAttachmentMimeType() != null
                ? note.getAttachmentMimeType()
                : "application/octet-stream";
        String filename = note.getAttachmentOriginalFilename() != null
                ? note.getAttachmentOriginalFilename()
                : "attachment";

        return new AttachmentDownload(resource, mimeType, filename);
    }

    private AttachmentType resolveAttachmentType(String contentType) {
        if (contentType == null) {
            return AttachmentType.FILE;
        }
        if (contentType.startsWith("image/")) {
            return AttachmentType.IMAGE;
        }
        if (contentType.equals("application/pdf")) {
            return AttachmentType.PDF;
        }
        return AttachmentType.FILE;
    }

    @Transactional
    public List<KnowledgeNoteResponse> getActiveNotesByWorkspace(Long workspaceId) {
        findWorkspace(workspaceId);

        return knowledgeNoteRepository.findByWorkspaceIdAndStatus(workspaceId, NoteStatus.ACTIVE)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
    @Transactional
    public KnowledgeNoteResponse getNoteById(Long noteId) {
        return mapToResponse(findNote(noteId));
    }
    @Transactional
    public KnowledgeNoteResponse updateNote(Long noteId, UpdateKnowledgeNoteRequest request) {
        KnowledgeNote note = findNote(noteId);

        note.setTitle(request.getTitle());
        note.setContent(request.getContent());
        note.setSourceType(request.getSourceType());
        note.setStatus(request.getStatus());

        return mapToResponse(knowledgeNoteRepository.save(note));
    }
    @Transactional
    public void deleteNote(Long noteId) {
        KnowledgeNote note = findNote(noteId);

        note.setStatus(NoteStatus.DELETED);

        if (note.getAttachmentPath() != null) {
            fileStorageService.delete(note.getAttachmentPath());
        }

        if (note.getCogneeItemId() != null) {
            try {
                memoryService.forget(
                        note.getWorkspace().getId(),
                        note.getCogneeItemId()
                );
            } catch (Exception e) {
                log.warn("Cognee forget failed for note {}: {}", note.getId(), e.getMessage());
            }
        }
    }

    private Workspace findWorkspace(Long workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Workspace not found with id " + workspaceId));
    }

    private KnowledgeNote findNote(Long noteId) {
        return knowledgeNoteRepository.findById(noteId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Knowledge note not found with id " + noteId));
    }

    private KnowledgeNoteResponse mapToResponse(KnowledgeNote note) {
        boolean hasDownloadableFile = note.getAttachmentType() != null
                && note.getAttachmentType() != AttachmentType.NONE
                && note.getAttachmentType() != AttachmentType.LINK
                && note.getAttachmentPath() != null;

        return KnowledgeNoteResponse.builder()
                .id(note.getId())
                .workspaceId(note.getWorkspace().getId())
                .title(note.getTitle())
                .content(note.getContent())
                .cogneeItemId(note.getCogneeItemId())
                .sourceType(note.getSourceType())
                .status(note.getStatus())
                .attachmentType(note.getAttachmentType())
                .attachmentOriginalFilename(note.getAttachmentOriginalFilename())
                .attachmentMimeType(note.getAttachmentMimeType())
                .attachmentUrl(hasDownloadableFile ? "/api/notes/" + note.getId() + "/attachment" : null)
                .linkUrl(note.getLinkUrl())
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();
    }
}