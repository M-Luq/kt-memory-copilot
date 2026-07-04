import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../../core/services/api.service';
import { Workspace } from '../../../core/services/models/workspace.model';

@Component({
  selector: 'app-workspace-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './workspace-list.component.html',
  styleUrl: './workspace-list.component.css'
})
export class WorkspaceList implements OnInit {

  private api = inject(ApiService);

  workspaces: Workspace[] = [];
  loading = true;
  error: string | null = null;

  showCreateForm = false;
  creating = false;
  newName = '';
  newDescription = '';

  ngOnInit(): void {
    this.loadWorkspaces();
  }

  loadWorkspaces(): void {
    this.loading = true;
    this.api.getWorkspaces().subscribe({
      next: data => {
        this.workspaces = data;
        this.loading = false;
      },
      error: err => {
        this.error = 'Could not reach the KT Memory Copilot API. Is the backend running on :8080?';
        this.loading = false;
        console.error(err);
      }
    });
  }

  createWorkspace(): void {
    if (!this.newName.trim()) {
      return;
    }

    this.creating = true;
    this.api.createWorkspace({ name: this.newName.trim(), description: this.newDescription.trim() })
      .subscribe({
        next: workspace => {
          this.workspaces = [workspace, ...this.workspaces];
          this.newName = '';
          this.newDescription = '';
          this.showCreateForm = false;
          this.creating = false;
        },
        error: err => {
          this.error = 'Could not create workspace.';
          this.creating = false;
          console.error(err);
        }
      });
  }

  deleteWorkspace(workspace: Workspace, event: Event): void {
    event.stopPropagation();
    event.preventDefault();

    if (!confirm(`Delete "${workspace.name}"? This also erases its Cognee memory dataset.`)) {
      return;
    }

    this.api.deleteWorkspace(workspace.id).subscribe({
      next: () => {
        this.workspaces = this.workspaces.filter(w => w.id !== workspace.id);
      },
      error: err => {
        this.error = 'Could not delete workspace.';
        console.error(err);
      }
    });
  }
}
