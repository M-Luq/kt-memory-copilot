import { Routes } from '@angular/router';
import { WorkspaceList } from './features/workspaces/workspace-list/workspace-list.component';
import {  WorkspaceDetailComponent } from './features/workspaces/workspace-detail/workspace-detail.component';

export const routes: Routes = [
  {
    path: '',
    component: WorkspaceList
  },
  {
    path: 'workspaces/:id',
    component: WorkspaceDetailComponent
}
];