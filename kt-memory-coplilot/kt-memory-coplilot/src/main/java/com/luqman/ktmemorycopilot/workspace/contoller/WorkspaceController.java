package com.luqman.ktmemorycopilot.workspace.contoller;

import com.luqman.ktmemorycopilot.workspace.dto.CreateWorkspaceRequest;
import com.luqman.ktmemorycopilot.workspace.dto.UpdateWorkspaceRequest;
import com.luqman.ktmemorycopilot.workspace.dto.WorkspaceResponse;
import com.luqman.ktmemorycopilot.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/workspaces")
@RequiredArgsConstructor
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    @PostMapping
    public WorkspaceResponse createWorkspace(@Valid @RequestBody CreateWorkspaceRequest request) {
        return workspaceService.createWorkspace(request);
    }

    @GetMapping
    public List<WorkspaceResponse> getAllWorkspaces() {
        return workspaceService.getAllWorkspaces();
    }
    @GetMapping("/{id}")
    public WorkspaceResponse getWorkspaceById(@PathVariable Long id){
        return  workspaceService.getWorkspaceById(id);
    }

    @PutMapping("/{id}")
    public WorkspaceResponse updateWorkspace(@PathVariable Long id,@Valid @RequestBody UpdateWorkspaceRequest request){
        return workspaceService.updateWorkspace(id,request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWorkspace(@PathVariable Long id) {
        workspaceService.deleteWorkspace(id);
    }
}