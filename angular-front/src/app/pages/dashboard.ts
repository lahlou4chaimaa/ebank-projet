import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, forkJoin, of, switchMap, timer } from 'rxjs';
import { CreditApi } from '../credit/credit.api';
import { AccountStat, BankAccount, CreditStats, OpsSummary } from '../credit/credit.model';

@Component({
  selector: 'app-dashboard',
  imports: [DecimalPipe, DatePipe, FormsModule],
  template: `
    <h2>Tableau de bord conseiller</h2>
    <div class="filters">
      <label>Du <input type="date" [(ngModel)]="from" /></label>
      <label>Au <input type="date" [(ngModel)]="to" /></label>
      <span class="live">● actualisation automatique (3 s) — {{ lastUpdate() | date: 'HH:mm:ss' }}</span>
    </div>

    <h3>Demandes de crédit (Angular + Discord)</h3>
    @if (stats(); as s) {
      <div class="kpis">
        <div class="kpi"><span>{{ s.pending }}</span>En attente</div>
        <div class="kpi"><span>{{ s.accepted }}</span>Acceptées</div>
        <div class="kpi"><span>{{ s.rejected }}</span>Refusées</div>
        <div class="kpi"><span>{{ formatDelay(s.averageDecisionSeconds) }}</span>Délai moyen de décision</div>
      </div>
    }

    <h3>Opérations bancaires en temps réel (Kafka Streams)</h3>
    @if (summary(); as o) {
      <div class="kpis">
        <div class="kpi"><span>{{ o.operationCount }}</span>Opérations</div>
        <div class="kpi"><span>{{ o.totalDebit | number: '1.0-2' }}</span>Total débits</div>
        <div class="kpi"><span>{{ o.totalCredit | number: '1.0-2' }}</span>Total crédits</div>
      </div>
    }
    <table>
      <thead><tr><th>Compte</th><th>Période</th><th>Nb opérations</th><th>Débits cumulés</th><th>Crédits cumulés</th></tr></thead>
      <tbody>
        @for (a of accountStats(); track a.accountId + a.period) {
          <tr><td>{{ a.accountId.substring(0, 8) }}…</td><td>{{ a.period }}</td><td>{{ a.operationCount }}</td>
              <td>{{ a.totalDebit | number: '1.0-2' }}</td><td>{{ a.totalCredit | number: '1.0-2' }}</td></tr>
        } @empty {
          <tr><td colspan="5">Aucune opération pour l'instant.</td></tr>
        }
      </tbody>
    </table>

    <h3>Simuler une opération (démo)</h3>
    <div class="filters">
      <select [(ngModel)]="opAccount">
        @for (acc of accounts(); track acc.id) {
          <option [value]="acc.id">{{ acc.id.substring(0, 8) }}… (client {{ acc.customerId }}, solde {{ acc.balance | number: '1.0-0' }})</option>
        }
      </select>
      <select [(ngModel)]="opType"><option>DEBIT</option><option>CREDIT</option></select>
      <input type="number" min="1" [(ngModel)]="opAmount" />
      <button (click)="simulate()" [disabled]="!opAccount">Envoyer</button>
      @if (opMessage()) { <span>{{ opMessage() }}</span> }
    </div>
  `,
  styles: `
    .filters { display: flex; gap: 1rem; align-items: center; flex-wrap: wrap; margin-bottom: 1rem; }
    .live { color: #16a34a; font-size: .85rem; }
    .kpis { display: flex; gap: 1rem; flex-wrap: wrap; margin-bottom: 1rem; }
    .kpi { padding: 1rem 1.4rem; border: 1px solid #ccd; border-radius: 8px; min-width: 150px; }
    .kpi span { display: block; font-size: 1.7rem; font-weight: 700; }
    table { border-collapse: collapse; width: 100%; margin: 1rem 0; }
    th, td { text-align: left; padding: .5rem .7rem; border-bottom: 1px solid #dde; }
    input, select { padding: .4rem; border: 1px solid #aab; border-radius: 6px; }
    button { padding: .45rem 1rem; border: 0; border-radius: 6px; background: #1d4ed8; color: #fff; cursor: pointer; }
  `,
})
export class Dashboard {
  private readonly api = inject(CreditApi);

  from = '';
  to = '';
  readonly stats = signal<CreditStats | null>(null);
  readonly summary = signal<OpsSummary | null>(null);
  readonly accountStats = signal<AccountStat[]>([]);
  readonly accounts = signal<BankAccount[]>([]);
  readonly lastUpdate = signal<Date | null>(null);
  readonly opMessage = signal('');
  opAccount = '';
  opType: 'DEBIT' | 'CREDIT' = 'DEBIT';
  opAmount = 100;

  constructor() {
    this.api.accounts().subscribe((a) => {
      this.accounts.set(a);
      if (a.length) this.opAccount = a[0].id;
    });

    // actualisation automatique toutes les 3 secondes
    timer(0, 3000)
      .pipe(
        switchMap(() =>
          forkJoin({
            stats: this.api.stats(this.from, this.to).pipe(catchError(() => of(null))),
            summary: this.api.opsSummary(this.from, this.to).pipe(catchError(() => of(null))),
            accounts: this.api.accountStats(this.from, this.to).pipe(catchError(() => of([] as AccountStat[]))),
          }),
        ),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe((r) => {
        this.stats.set(r.stats);
        this.summary.set(r.summary);
        this.accountStats.set(r.accounts);
        this.lastUpdate.set(new Date());
      });
  }

  formatDelay(seconds: number | null): string {
    if (seconds === null) return '—';
    if (seconds < 60) return `${Math.round(seconds)} s`;
    if (seconds < 3600) return `${Math.floor(seconds / 60)} min ${Math.round(seconds % 60)} s`;
    return `${(seconds / 3600).toFixed(1)} h`;
  }

  simulate() {
    this.opMessage.set('');
    this.api.operate(this.opAccount, this.opType, this.opAmount).subscribe({
      next: () => this.opMessage.set('Opération enregistrée ✔'),
      error: (e) => this.opMessage.set(e.error?.message ?? 'Échec de l\'opération'),
    });
  }
}
