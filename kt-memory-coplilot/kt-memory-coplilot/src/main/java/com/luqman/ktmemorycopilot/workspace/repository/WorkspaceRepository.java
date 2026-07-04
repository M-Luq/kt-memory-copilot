package com.luqman.ktmemorycopilot.workspace.repository;

import com.luqman.ktmemorycopilot.workspace.entity.Workspace;
import com.luqman.ktmemorycopilot.workspace.enums.WorkspaceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkspaceRepository extends JpaRepository<Workspace, Long> {
    List<Workspace> findByStatus(WorkspaceStatus status);
}