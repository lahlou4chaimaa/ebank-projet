import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CreditApi } from '../credit/credit.api';

@Component({
  selector: 'app-new-request',
  imports: [FormsModule],
  template: `
    <h2>Nouvelle demande de crédit</h2>
    @if (reference()) {
      <div class="ok">
        ✅ Demande enregistrée — référence <strong>{{ reference() }}</strong> (statut : En attente).
        <div><button (click)="reset()">Faire une autre demande</button></div>
      </div>
    } @else if (confirming()) {
      <div class="card">
        <p>Vous allez déposer une demande de <strong>{{ amount }}</strong> sur <strong>{{ duration }}</strong> mois.</p>
        <button (click)="confirm()" [disabled]="busy()">Confirmer le dépôt</button>
        <button class="secondary" (click)="confirming.set(false)">Modifier</button>
      </div>
    } @else {
      <div class="card">
        <label>Montant du crédit
          <input type="number" min="1" [(ngModel)]="amount" name="amount" />
        </label>
        <label>Durée (mois)
          <input type="number" min="1" max="360" [(ngModel)]="duration" name="duration" />
        </label>
        <button (click)="review()" [disabled]="!amount || !duration">Continuer</button>
      </div>
    }
    @if (error()) { <p class="err">{{ error() }}</p> }
  `,
  styles: `
    .card, .ok { max-width: 420px; display: grid; gap: .8rem; padding: 1rem; border: 1px solid #ccd; border-radius: 8px; }
    label { display: grid; gap: .25rem; font-weight: 600; }
    input { padding: .5rem; border: 1px solid #aab; border-radius: 6px; }
    button { padding: .55rem 1rem; border: 0; border-radius: 6px; background: #1d4ed8; color: #fff; cursor: pointer; }
    button.secondary { background: #64748b; margin-left: .5rem; }
    button:disabled { opacity: .5; cursor: default; }
    .ok { background: #ecfdf5; border-color: #10b981; }
    .err { color: #b91c1c; }
  `,
})
export class NewRequest {
  private readonly api = inject(CreditApi);
  amount: number | null = null;
  duration: number | null = null;
  readonly confirming = signal(false);
  readonly busy = signal(false);
  readonly reference = signal('');
  readonly error = signal('');

  review() {
    this.error.set('');
    this.confirming.set(true);
  }

  confirm() {
    this.busy.set(true);
    this.api.create(this.amount!, this.duration!).subscribe({
      next: (r) => {
        this.reference.set(r.reference);
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(e.error?.message ?? 'Le dépôt a échoué (service indisponible ?)');
        this.busy.set(false);
        this.confirming.set(false);
      },
    });
  }

  reset() {
    this.reference.set('');
    this.confirming.set(false);
    this.amount = null;
    this.duration = null;
  }
}
