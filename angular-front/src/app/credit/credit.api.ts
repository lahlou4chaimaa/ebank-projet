import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API } from '../env';
import { AccountStat, BankAccount, CreditRequest, CreditStats, CreditStatus, OpsSummary } from './credit.model';

@Injectable({ providedIn: 'root' })
export class CreditApi {
  private readonly http = inject(HttpClient);
  private readonly credits = `${API}/CREDIT-SERVICE/credits`;
  private readonly analytics = `${API}/ANALYTICS-SERVICE/analytics`;
  private readonly ebank = `${API}/EBANK-SERVICE/accounts`;

  private period(from?: string, to?: string): HttpParams {
    let p = new HttpParams();
    if (from) p = p.set('from', from);
    if (to) p = p.set('to', to);
    return p;
  }

  create(amount: number, durationMonths: number) {
    return this.http.post<CreditRequest>(this.credits, { amount, durationMonths });
  }
  mine() {
    return this.http.get<CreditRequest[]>(`${this.credits}/me`);
  }
  all(status?: CreditStatus) {
    return this.http.get<CreditRequest[]>(this.credits, { params: status ? { status } : {} });
  }
  decide(id: number, accepted: boolean, reason: string) {
    return this.http.put<CreditRequest>(`${this.credits}/${id}/decision`, { accepted, reason });
  }
  stats(from?: string, to?: string) {
    return this.http.get<CreditStats>(`${this.credits}/stats`, { params: this.period(from, to) });
  }
  linkCode() {
    return this.http.post<{ code: string; expiresAt: string }>(`${this.credits}/discord/link-code`, {});
  }
  discordStatus() {
    return this.http.get<{ linked: boolean }>(`${this.credits}/discord/status`);
  }

  accountStats(from?: string, to?: string) {
    return this.http.get<AccountStat[]>(`${this.analytics}/accounts`, { params: this.period(from, to) });
  }
  opsSummary(from?: string, to?: string) {
    return this.http.get<OpsSummary>(`${this.analytics}/summary`, { params: this.period(from, to) });
  }

  accounts() {
    return this.http.get<BankAccount[]>(this.ebank);
  }
  operate(accountId: string, type: 'DEBIT' | 'CREDIT', amount: number) {
    return this.http.post(`${this.ebank}/${accountId}/operations`, { type, amount });
  }
}
