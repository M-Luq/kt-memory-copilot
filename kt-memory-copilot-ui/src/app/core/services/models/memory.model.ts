export interface AskMemoryRequest {
  workspaceId: number;
  question: string;
}

export interface AskMemoryResponse {
  workspaceId: number;
  question: string;
  answer: string;
}

export interface ExploreConnectionsRequest {
  workspaceId: number;
  topic: string;
}

export interface ExploreConnectionsResponse {
  workspaceId: number;
  topic: string;
  insight: string;
}

export interface ImproveMemoryResponse {
  workspaceId: number;
  status: 'OK' | 'FAILED';
  detail: string;
}

export interface ChatMessage {
  role: 'user' | 'assistant';
  text: string;
}
