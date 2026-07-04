import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../../../core/services/api.service';
import { Workspace } from '../../../core/services/models/workspace.model';
import { KnowledgeNote, SOURCE_TYPES, SourceType } from '../../../core/services/models/knowledge-note.model';
import { ChatMessage } from '../../../core/services/models/memory.model';
import { KnowledgeGraphComponent } from '../knowledge-graph/knowledge-graph.component';

type Tab = 'notes' | 'ask' | 'graph';

@Component({
  selector: 'app-workspace-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, KnowledgeGraphComponent],
  templateUrl: './workspace-detail.component.html',
  styleUrl: './workspace-detail.component.css'
})
export class WorkspaceDetailComponent implements OnInit {

  private api = inject(ApiService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  workspaceId!: number;
  workspace: Workspace | null = null;
  notes: KnowledgeNote[] = [];
  sourceTypes = SOURCE_TYPES;

  activeTab: Tab = 'notes';
  loading = true;
  error: string | null = null;

  // note create/edit form state
  showNoteForm = false;
  editingNoteId: number | null = null;
  noteTitle = '';
  noteContent = '';
  noteSourceType: SourceType = 'KT_NOTE';
  noteFile: File | null = null;
  noteFileName = '';
  noteLinkUrl = '';
  savingNote = false;

  // ask memory chat state
  messages: ChatMessage[] = [];
  question = '';
  asking = false;

  ngOnInit(): void {
    this.workspaceId = Number(this.route.snapshot.paramMap.get('id'));
    this.loadWorkspace();
    this.loadNotes();
  }

  loadWorkspace(): void {
    this.api.getWorkspace(this.workspaceId).subscribe({
      next: workspace => {
        this.workspace = workspace;
        this.loading = false;
      },
      error: err => {
        this.error = 'Workspace not found.';
        this.loading = false;
        console.error(err);
      }
    });
  }

  loadNotes(): void {
    this.api.getNotes(this.workspaceId).subscribe({
      next: notes => (this.notes = notes),
      error: err => console.error(err)
    });
  }

  setTab(tab: Tab): void {
    this.activeTab = tab;
  }

  // ----- Notes CRUD -----

  openCreateForm(): void {
    this.editingNoteId = null;
    this.noteTitle = '';
    this.noteContent = '';
    this.noteSourceType = 'KT_NOTE';
    this.noteFile = null;
    this.noteFileName = '';
    this.noteLinkUrl = '';
    this.showNoteForm = true;
  }

  openEditForm(note: KnowledgeNote): void {
    this.editingNoteId = note.id;
    this.noteTitle = note.title;
    this.noteContent = note.content;
    this.noteSourceType = note.sourceType;
    // Attachments aren't editable after the fact yet - only text/status.
    this.noteFile = null;
    this.noteFileName = '';
    this.noteLinkUrl = '';
    this.showNoteForm = true;
  }

  cancelNoteForm(): void {
    this.showNoteForm = false;
    this.editingNoteId = null;
    this.noteFile = null;
    this.noteFileName = '';
    this.noteLinkUrl = '';
  }

  onNoteFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files.length > 0 ? input.files[0] : null;
    this.noteFile = file;
    this.noteFileName = file ? file.name : '';
  }

  clearNoteFile(): void {
    this.noteFile = null;
    this.noteFileName = '';
  }

  /** A note is valid with just content, just a file, or just a link - any one is enough. */
  canSaveNote(): boolean {
    return !!this.noteTitle.trim() &&
      (!!this.noteContent.trim() || !!this.noteFile || !!this.noteLinkUrl.trim());
  }

  saveNote(): void {
    if (!this.canSaveNote()) {
      return;
    }

    this.savingNote = true;

    if (this.editingNoteId) {
      this.api.updateNote(this.editingNoteId, {
        title: this.noteTitle.trim(),
        content: this.noteContent.trim(),
        sourceType: this.noteSourceType,
        status: 'ACTIVE'
      }).subscribe({
        next: updated => {
          this.notes = this.notes.map(n => (n.id === updated.id ? updated : n));
          this.savingNote = false;
          this.cancelNoteForm();
        },
        error: err => {
          this.savingNote = false;
          console.error(err);
        }
      });
    } else {
      this.api.createNote(this.workspaceId, {
        title: this.noteTitle.trim(),
        content: this.noteContent.trim(),
        sourceType: this.noteSourceType,
        file: this.noteFile ?? undefined,
        linkUrl: this.noteLinkUrl.trim() || undefined
      }).subscribe({
        next: created => {
          this.notes = [created, ...this.notes];
          this.savingNote = false;
          this.cancelNoteForm();
        },
        error: err => {
          this.savingNote = false;
          console.error(err);
        }
      });
    }
  }

  attachmentUrl(note: KnowledgeNote): string {
    return this.api.attachmentUrl(note.id);
  }

  deleteNote(note: KnowledgeNote): void {
    if (!confirm(`Delete "${note.title}"? Cognee will forget this note too.`)) {
      return;
    }

    this.api.deleteNote(note.id).subscribe({
      next: () => {
        this.notes = this.notes.filter(n => n.id !== note.id);
      },
      error: err => console.error(err)
    });
  }

  // ----- Ask memory -----

  askMemory(): void {
    const trimmed = this.question.trim();
    if (!trimmed || this.asking) {
      return;
    }

    this.messages.push({ role: 'user', text: trimmed });
    this.question = '';
    this.asking = true;

    this.api.askMemory({ workspaceId: this.workspaceId, question: trimmed }).subscribe({
      next: response => {
        this.messages.push({ role: 'assistant', text: response.answer });
        this.asking = false;
      },
      error: err => {
        this.messages.push({
          role: 'assistant',
          text: 'Something went wrong reaching Cognee. Check the backend logs and your COGNEE_API_KEY.'
        });
        this.asking = false;
        console.error(err);
      }
    });
  }

  // ----- Workspace -----

  deleteWorkspace(): void {
    if (!this.workspace) {
      return;
    }
    if (!confirm(`Delete workspace "${this.workspace.name}" and all of its memory?`)) {
      return;
    }

    this.api.deleteWorkspace(this.workspaceId).subscribe({
      next: () => this.router.navigate(['/']),
      error: err => console.error(err)
    });
  }
}
