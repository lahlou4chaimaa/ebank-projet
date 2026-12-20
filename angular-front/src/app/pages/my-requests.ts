import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { CreditApi } from '../credit/credit.api';
import { CreditRequest, STATUS_LABEL } from '../credit/credit.model';

@Component({
  selector: 'app-my-requests',
  imports: [DatePipe, DecimalPipe],
  template: `
    <h2>Mes demandes de crédit</h2>
    <button class="secondary" (click)="load()">Rafraîchir</button>
    @if (requests().length === 0) {
      <p>Aucune demande pour le moment.</p>
    } @else {
      <table>
        <thead><tr><th>Référence</th><th>Montant</th><th>Durée</th><th>Canal</th><th>Statut</th><th>Décision</th><th>Déposée le</th></tr></thead>
        <tbody>
          @for (r of requests(); track r.id) {
            <tr>
              <td>{{ r.reference }}</td>
              <td>{{ r.amount | number: '1.0-2' }}</td>
              <td>{{ r.durationMonths }} mois</td>
              <td>{{ r.channel }}</td>
              <td><span class="badge" [class]="r.status">{{ label[r.status] }}</span></td>
              <td>{{ r.decisionReason ?? '—' }}</td>
              <td>{{ r.createdAt | date: 'dd/MM/yyyy HH:mm' }}</td>
            </tr>
          }
        </tbody>
      </table>
    }

    <h3>Mon compte Discord</h3>
    <div class="card">
      @if (linked()) {
        <p>✅ Votre compte Discord est rattaché à votre identité E-Bank.</p>
      } @else {
        <p>Associez votre compte Discord pour déposer une demande depuis le chatbot.</p>
      }
      <button (click)="generate()">Générer un code de liaison</button>
      @if (code()) {
        <p>Dans Discord, envoyez au bot : <code>!lier {{ code() }}</code>
          <br /><small>Code à usage unique, valable 10 minutes.</small></p>
      }
    </div>
  `,
  styles: `
    table { border-collapse: collapse; width: 100%; margin: 1rem 0; }
    th, td { text-align: left; padding: .5rem .7rem; border-bottom: 1px solid #dde; }
    .badge { padding: .15rem .55rem; border-radius: 99px; font-size: .85rem; }
    .EN_ATTENTE { background: #fef3c7; } .ACCEPTEE { background: #d1fae5; } .REFUSEE { background: #fee2e2; }
    .card { max-width: 480px; padding: 1rem; border: 1px solid #ccd; border-radius: 8px; }
    button { padding: .5rem 1rem; border: 0; border-radius: 6px; background: #1d4ed8; color: #fff; cursor: pointer; }
    button.secondary { background: #64748b; }
    code { background: #eef; padding: .2rem .5rem; border-radius: 4px; font-size: 1.1rem; }
  `,
})
export class MyRequests {
  private readonly api = inject(CreditApi);
  readonly label = STATUS_LABEL;
  readonly requests = signal<CreditRequest[]>([]);
  readonly code = signal('');
  readonly linked = signal(false);

  constructor() {
    this.load();
  }

  load() {
    this.api.mine().subscribe((r) => this.requests.set(r));
    this.api.discordStatus().subscribe((s) => this.linked.set(s.linked));
  }

  generate() {
    this.api.linkCode().subscribe((c) => this.code.set(c.code));
  }
}
