import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { WorkspaceList } from './workspace-list.component';

describe('WorkspaceList', () => {
  let component: WorkspaceList;
  let fixture: ComponentFixture<WorkspaceList>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WorkspaceList],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    })
    .compileComponents();

    fixture = TestBed.createComponent(WorkspaceList);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
