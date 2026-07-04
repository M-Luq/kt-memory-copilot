package com.luqman.ktmemorycopilot.knowledge.controller;

import com.luqman.ktmemorycopilot.knowledge.dto.CreateKnowledgeNoteRequest;
import com.luqman.ktmemorycopilot.knowledge.dto.KnowledgeNoteResponse;
import com.luqman.ktmemorycopilot.knowledge.dto.UpdateKnowledgeNoteRequest;
import com.luqman.ktmemorycopilot.knowledge.service.KnowledgeNoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class KnowledgeNoteController {

    private final KnowledgeNoteService knowledgeNoteService;

    /**
     * multipart/form-data now instead of JSON, so a note can optionally carry
     * a file (image/PDF/other doc) alongside its text fields. From a plain
     * HTML form or fetch(), send fields "title", "content", "sourceType",
     * optionally "file" (binary) and/or "linkUrl".
     */
    @PostMapping(value = "/workspaces/{workspaceId}/notes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeNoteResponse createNote(
            @PathVariable Long workspaceId,
            @Valid @ModelAttribute CreateKnowledgeNoteRequest request) {

        return knowledgeNoteService.createNote(workspaceId, request);
    }

    @GetMapping("/workspaces/{workspaceId}/notes")
    public List<KnowledgeNoteResponse> getNotesByWorkspace(@PathVariable Long workspaceId) {
        return knowledgeNoteService.getActiveNotesByWorkspace(workspaceId);
    }

    @GetMapping("/notes/{noteId}")
    public KnowledgeNoteResponse getNoteById(@PathVariable Long noteId) {
        return knowledgeNoteService.getNoteById(noteId);
    }

    @PutMapping("/notes/{noteId}")
    public KnowledgeNoteResponse updateNote(
            @PathVariable Long noteId,
            @Valid @RequestBody UpdateKnowledgeNoteRequest request) {

        return knowledgeNoteService.updateNote(noteId, request);
    }

    @DeleteMapping("/notes/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNote(@PathVariable Long noteId) {
        knowledgeNoteService.deleteNote(noteId);
    }

    /** Serves a note's stored attachment (image/PDF/file) back for viewing/download. */
    @GetMapping("/notes/{noteId}/attachment")
    public ResponseEntity<Resource> getAttachment(@PathVariable Long noteId) {
        KnowledgeNoteService.AttachmentDownload download = knowledgeNoteService.getAttachment(noteId);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.mimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + download.filename() + "\"")
                .body(download.resource());
    }
}
