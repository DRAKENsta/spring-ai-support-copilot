import { Routes } from '@angular/router';
import { adminGuard, authGuard } from './core/auth.guard';
import { DocumentsPageComponent } from './pages/documents-page.component';
import { LoginPageComponent } from './pages/login-page.component';
import { QaPageComponent } from './pages/qa-page.component';
import { ShellComponent } from './pages/shell.component';
import { TriagePageComponent } from './pages/triage-page.component';

export const routes: Routes = [
  { path: 'login', component: LoginPageComponent },
  {
    path: '',
    component: ShellComponent,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'qa' },
      { path: 'qa', component: QaPageComponent },
      { path: 'triage', component: TriagePageComponent },
      { path: 'documents', component: DocumentsPageComponent, canActivate: [adminGuard] },
    ],
  },
  { path: '**', redirectTo: 'qa' },
];
