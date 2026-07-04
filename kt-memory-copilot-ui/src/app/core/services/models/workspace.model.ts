export type WorkspaceStatus = 'ACTIVE' | 'ARCHIVED' | 'DELETED';

export interface Workspace {
  id: number;
  name: string;
  description: string;
  status: WorkspaceStatus;
  createdAt: string;
  updatedAt: string;
}

export interface CreateWorkspaceRequest {
  name: string;
  description?: string;
}

export interface UpdateWorkspaceRequest {
  name: string;
  description?: string;
}
