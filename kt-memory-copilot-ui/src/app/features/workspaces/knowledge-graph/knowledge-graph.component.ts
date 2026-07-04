import { Component, Input, OnChanges, SimpleChanges, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ApiService } from '../../../core/services/api.service';
import { KnowledgeNote, SourceType } from '../../../core/services/models/knowledge-note.model';
import { ImproveMemoryResponse } from '../../../core/services/models/memory.model';

interface GraphNode {
  note: KnowledgeNote;
  x: number;
  y: number;
  color: string;
}

const SOURCE_TYPE_COLORS: Record<SourceType, string> = {
  KT_NOTE: '#7c9eff',
  ISSUE_FIX: '#f87171',
  ARCHITECTURE: '#fbbf24',
  CODE_NOTE: '#4ade80',
  LEARNING: '#c084fc'
};

@Component({
  selector: 'app-knowledge-graph',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './knowledge-graph.component.html',
  styleUrl: './knowledge-graph.component.css'
})
export class KnowledgeGraphComponent implements OnChanges {

  private api = inject(ApiService);

  @Input({ required: true }) workspaceId!: number;
  @Input({ required: true }) workspaceName = 'Workspace';
  @Input() notes: KnowledgeNote[] = [];

  nodes: GraphNode[] = [];
  centerX = 260;
  centerY = 220;
  radius = 170;

  selectedNote: KnowledgeNote | null = null;
  exploring = false;
  insight: string | null = null;
  exploreError: string | null = null;

  improving = false;
  improveResult: ImproveMemoryResponse | null = null;

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['notes']) {
      this.layoutNodes();
    }
  }

  private layoutNodes(): void {
    const count = this.notes.length;

    this.nodes = this.notes.map((note, index) => {
      const angle = (2 * Math.PI * index) / Math.max(count, 1) - Math.PI / 2;
      return {
        note,
        x: this.centerX + this.radius * Math.cos(angle),
        y: this.centerY + this.radius * Math.sin(angle),
        color: SOURCE_TYPE_COLORS[note.sourceType] ?? '#7c9eff'
      };
    });
  }

  selectNote(node: GraphNode): void {
    this.selectedNote = node.note;
    this.insight = null;
    this.exploreError = null;
    this.exploring = true;

    this.api.exploreConnections({ workspaceId: this.workspaceId, topic: node.note.title })
      .subscribe({
        next: response => {
          this.insight = response.insight;
          this.exploring = false;
        },
        error: err => {
          this.exploreError = 'Cognee could not be reached for this lookup. Check your COGNEE_API_KEY.';
          this.exploring = false;
          console.error(err);
        }
      });
  }

  closePanel(): void {
    this.selectedNote = null;
    this.insight = null;
    this.exploreError = null;
  }

  runImprove(): void {
    this.improving = true;
    this.improveResult = null;

    this.api.improveMemory(this.workspaceId).subscribe({
      next: result => {
        this.improveResult = result;
        this.improving = false;
      },
      error: err => {
        this.improveResult = { workspaceId: this.workspaceId, status: 'FAILED', detail: 'Request failed' };
        this.improving = false;
        console.error(err);
      }
    });
  }
}
