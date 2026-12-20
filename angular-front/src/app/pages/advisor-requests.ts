import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CreditApi } from '../credit/credit.api';
import { CreditRequest, CreditStatus, STATUS_LABEL } from '../credit/credit.model';

@Component({
  selector: 'app-advisor-requests',
  imports: [DatePipe, DecimalPipe, FormsModule],
  template: `
    <h2>Demandes de crédit</h2>
    <label>Filtre :
      <select [(ngModel)]="filter" (ngModelChange)="load()">
        <option value="">Toutes</option>
        <option value="EN_ATTENTE">En attente</option>
        <option value="ACCEPTEE">Acceptées</option>
        <option value="REFUSEE">Refusées</option>
      </select>
    </label>
    <button class="secondary" (click)="load()">Rafraîchir</button>
    @if (error()) { <p class="err">{{ error() }}</p> }
    <table>
      <thead><tr><th>Référence</th><th>Client</th><th>Montant</th><th>Durée</th><th>Canal</th><th>Statut</th><th>Déposée le</th><th>Décision</th></tr></thead>
      <tbody>
        @for (r of requests(); track r.id) {
          <tr>
            <td>{{ r.reference }}</td>
            <td>#{{ r.customerId }}</td>
            <td>{{ r.amount | number: '1.0-2' }}</td>
            <td>{{ r.durationMonths }} mois</td>
            <td>{{ r.channel }}</td>
            <td><span class="badge" [class]="r.status">{{ label[r.status] }}</span></td>
            <td>{{ r.createdAt | date: 'dd/MM/yyyy HH:mm' }}</td>
            <td>
              @if (r.status === 'EN_ATTENTE') {
                <input placeholder="Motif (obligatoire si refus)" [(ngModel)]="reasons[r.id]" />
                <button (click)="decide(r, true)">Accepter</button>
                <button class="danger" (click)="decide(r, false)">Refuser</button>
              } @else {
                {{ r.decisionReason ?? '—' }} <small>(par {{ r.decidedBy }})</small>
              }
            </td>
          </tr>
        }
      </tbody>
    </table>
  `,
  styles: `
    table { border-collapse: collapse; width: 100%; margin: 1rem 0; }
    th, td { text-align: left; padding: .5rem .7rem; border-bottom: 1px solid #dde; vertical-align: top; }
    .badge { padding: .15rem .55rem; border-radius: 99px; font-size: .85rem; }
    .EN_ATTENTE { background: #fef3c7; } .ACCEPTEE { background: #d1fae5; } .REFUSEE { background: #fee2e2; }
    button { padding: .4rem .8rem; border: 0; border-radius: 6px; background: #16a34a; color: #fff; cursor: pointer; margin-left: .3rem; }
    button.danger { background: #dc2626; } button.secondary { background: #64748b; }
    input { padding: .4rem; border: 1px solid #aab; border-radius: 6px; }
    .err { color: #b91c1c; }
  `,
})
export class AdvisorRequests {
  private readonly api = inject(CreditApi);
  readonly label = STATUS_LABEL;
  readonly requests = signal<CreditRequest[]>([]);
  readonly error = signal('');
  filter: '' | CreditStatus = '';
  reasons: Record<number, string> = {};

  constructor() {
    this.load();
  }

  load() {
    this.api.all(this.filter || undefined).subscribe((r) => this.requests.set(r));
  }

  decide(r: CreditRequest, accepted: boolean) {
    this.error.set('');
    this.api.decide(r.id, accepted, this.reasons[r.id] ?? '').subscribe({
      next: () => this.load(),
      error: (e) => this.error.set(e.error?.message ?? 'Décision impossible'),
    });
  }
}
