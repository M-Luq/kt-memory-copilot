package com.luqman.ktmemorycopilot.workspace.service;

import com.luqman.ktmemorycopilot.common.exception.ResourceNotFoundException;
import com.luqman.ktmemorycopilot.workspace.dto.CreateWorkspaceRequest;
import com.luqman.ktmemorycopilot.workspace.dto.UpdateWorkspaceRequest;
import com.luqman.ktmemorycopilot.workspace.dto.WorkspaceResponse;
import com.luqman.ktmemorycopilot.workspace.entity.Workspace;
import com.luqman.ktmemorycopilot.workspace.enums.WorkspaceStatus;
import com.luqman.ktmemorycopilot.workspace.repository.WorkspaceRepository;
import com.luqman.ktmemorycopilot.memory.service.MemoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final MemoryService memoryService;

    public WorkspaceResponse createWorkspace(CreateWorkspaceRequest request) {
        Workspace workspace = Workspace.builder()
                .name(request.getName())
                .description(request.getDescription())
                .build();

        return mapToResponse(workspaceRepository.save(workspace));
    }

    public List<WorkspaceResponse> getAllWorkspaces() {

        return workspaceRepository.findByStatus(WorkspaceStatus.ACTIVE)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public WorkspaceResponse getWorkspaceById(Long id) {

        return mapToResponse(findWorkspace(id));
    }



    private Workspace findWorkspace (Long id){
        return workspaceRepository.findById(id).orElseThrow(()-> new ResourceNotFoundException("Workspace not found with id: "+ id));
    }
    private WorkspaceResponse mapToResponse(Workspace workspace) {
        return WorkspaceResponse.builder()
                .id(workspace.getId())
                .name(workspace.getName())
                .description(workspace.getDescription())
                .status(workspace.getStatus())
                .createdAt(workspace.getCreatedAt())
                .updatedAt(workspace.getUpdatedAt())
                .build();
    }

    public WorkspaceResponse updateWorkspace(Long id, UpdateWorkspaceRequest request) {
        Workspace workspace = findWorkspace(id);
            workspace.setName(request.getName());
            workspace.setDescription(request.getDescription());
            return mapToResponse(workspaceRepository.save(workspace));
        }

    @Transactional
    public void deleteWorkspace(Long id) {

        Workspace workspace = findWorkspace(id);

        workspace.setStatus(WorkspaceStatus.DELETED);

        try {
            memoryService.forgetWorkspace(id);
        } catch (Exception e) {
            log.warn("Cognee forget-dataset failed for workspace {}: {}", id, e.getMessage());
        }
    }



}