import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CreateWorkspaceRequest, UpdateWorkspaceRequest, Workspace } from './models/workspace.model';
import { CreateKnowledgeNoteRequest, KnowledgeNote, UpdateKnowledgeNoteRequest } from './models/knowledge-note.model';
import {
  AskMemoryRequest,
  AskMemoryResponse,
  ExploreConnectionsRequest,
  ExploreConnectionsResponse,
  ImproveMemoryResponse
} from './models/memory.model';

@Injectable({
  providedIn: 'root'
})
export class ApiService {

  private http = inject(HttpClient);

  private baseUrl = 'http://localhost:8080/api';

  // ----- Workspaces -----

  getWorkspaces(): Observable<Workspace[]> {
    return this.http.get<Workspace[]>(`${this.baseUrl}/workspaces`);
  }

  getWorkspace(id: number): Observable<Workspace> {
    return this.http.get<Workspace>(`${this.baseUrl}/workspaces/${id}`);
  }

  createWorkspace(request: CreateWorkspaceRequest): Observable<Workspace> {
    return this.http.post<Workspace>(`${this.baseUrl}/workspaces`, request);
  }

  updateWorkspace(id: number, request: UpdateWorkspaceRequest): Observable<Workspace> {
    return this.http.put<Workspace>(`${this.baseUrl}/workspaces/${id}`, request);
  }

  deleteWorkspace(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/workspaces/${id}`);
  }

  // ----- Knowledge notes -----

  getNotes(workspaceId: number): Observable<KnowledgeNote[]> {
    return this.http.get<KnowledgeNote[]>(`${this.baseUrl}/workspaces/${workspaceId}/notes`);
  }

  getNote(noteId: number): Observable<KnowledgeNote> {
    return this.http.get<KnowledgeNote>(`${this.baseUrl}/notes/${noteId}`);
  }

  createNote(workspaceId: number, request: CreateKnowledgeNoteRequest): Observable<KnowledgeNote> {
    const formData = new FormData();
    formData.append('title', request.title);
    formData.append('content', request.content ?? '');
    formData.append('sourceType', request.sourceType);
    if (request.file) {
      formData.append('file', request.file, request.file.name);
    }
    if (request.linkUrl) {
      formData.append('linkUrl', request.linkUrl);
    }
    // No explicit Content-Type header - the browser sets the multipart
    // boundary itself; setting it manually breaks the upload.
    return this.http.post<KnowledgeNote>(`${this.baseUrl}/workspaces/${workspaceId}/notes`, formData);
  }

  attachmentUrl(noteId: number): string {
    return `${this.baseUrl}/notes/${noteId}/attachment`;
  }

  updateNote(noteId: number, request: UpdateKnowledgeNoteRequest): Observable<KnowledgeNote> {
    return this.http.put<KnowledgeNote>(`${this.baseUrl}/notes/${noteId}`, request);
  }

  deleteNote(noteId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/notes/${noteId}`);
  }

  // ----- Cognee memory -----

  askMemory(request: AskMemoryRequest): Observable<AskMemoryResponse> {
    return this.http.post<AskMemoryResponse>(`${this.baseUrl}/memory/ask`, request);
  }

  exploreConnections(request: ExploreConnectionsRequest): Observable<ExploreConnectionsResponse> {
    return this.http.post<ExploreConnectionsResponse>(`${this.baseUrl}/memory/explore`, request);
  }

  improveMemory(workspaceId: number): Observable<ImproveMemoryResponse> {
    return this.http.post<ImproveMemoryResponse>(`${this.baseUrl}/memory/${workspaceId}/improve`, {});
  }
}
