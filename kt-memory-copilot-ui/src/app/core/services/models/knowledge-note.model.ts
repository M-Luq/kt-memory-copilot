export type SourceType = 'KT_NOTE' | 'ISSUE_FIX' | 'ARCHITECTURE' | 'CODE_NOTE' | 'LEARNING';
export type NoteStatus = 'ACTIVE' | 'OUTDATED' | 'DELETED';
export type AttachmentType = 'NONE' | 'IMAGE' | 'PDF' | 'FILE' | 'LINK';

export const SOURCE_TYPES: SourceType[] = [
  'KT_NOTE',
  'ISSUE_FIX',
  'ARCHITECTURE',
  'CODE_NOTE',
  'LEARNING'
];

export interface KnowledgeNote {
  id: number;
  workspaceId: number;
  title: string;
  content: string;
  cogneeItemId?: string;
  sourceType: SourceType;
  status: NoteStatus;
  attachmentType?: AttachmentType;
  attachmentOriginalFilename?: string;
  attachmentMimeType?: string;
  /** Relative API path to GET, e.g. "/api/notes/12/attachment" - only set for IMAGE/PDF/FILE. */
  attachmentUrl?: string;
  /** Set only when attachmentType === 'LINK'. */
  linkUrl?: string;
  createdAt: string;
  updatedAt: string;
}

/**
 * Sent as multipart/form-data (not JSON) since a note can optionally carry a
 * file. Build this into a FormData via ApiService.createNote - see there.
 */
export interface CreateKnowledgeNoteRequest {
  title: string;
  content: string;
  sourceType: SourceType;
  file?: File;
  linkUrl?: string;
}

export interface UpdateKnowledgeNoteRequest {
  title: string;
  content: string;
  sourceType: SourceType;
  status: NoteStatus;
}
