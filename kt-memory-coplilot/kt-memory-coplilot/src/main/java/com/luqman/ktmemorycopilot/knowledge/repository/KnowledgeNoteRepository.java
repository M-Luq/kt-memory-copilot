package com.luqman.ktmemorycopilot.knowledge.repository;

import com.luqman.ktmemorycopilot.knowledge.entity.KnowledgeNote;
import com.luqman.ktmemorycopilot.knowledge.enums.NoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KnowledgeNoteRepository extends JpaRepository<KnowledgeNote, Long> {

    List<KnowledgeNote> findByWorkspaceIdAndStatus(Long workspaceId, NoteStatus status);
}