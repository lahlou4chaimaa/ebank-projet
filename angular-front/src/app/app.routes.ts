import { Routes } from '@angular/router';
import { homeGuard, roleGuard } from './auth/role.guard';
import { Accounts } from './accounts/accounts';
import { BotUi } from './bot-ui/bot-ui';
import { AdvisorRequests } from './pages/advisor-requests';
import { Dashboard } from './pages/dashboard';
import { MyRequests } from './pages/my-requests';
import { NewRequest } from './pages/new-request';

export const routes: Routes = [
  { path: '', pathMatch: 'full', canActivate: [homeGuard], children: [] },
  { path: 'new-request', component: NewRequest, canActivate: [roleGuard('CLIENT')] },
  { path: 'my-requests', component: MyRequests, canActivate: [roleGuard('CLIENT')] },
  { path: 'accounts', component: Accounts },
  { path: 'chat', component: BotUi },
  { path: 'advisor', component: AdvisorRequests, canActivate: [roleGuard('CONSEILLER')] },
  { path: 'dashboard', component: Dashboard, canActivate: [roleGuard('CONSEILLER')] },
  { path: '**', redirectTo: '' },
];
