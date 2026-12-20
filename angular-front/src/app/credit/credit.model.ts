export type CreditStatus = 'EN_ATTENTE' | 'ACCEPTEE' | 'REFUSEE';

export interface CreditRequest {
  id: number;
  reference: string;
  customerId: number;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  channel: 'ANGULAR' | 'DISCORD';
  decisionReason?: string;
  decidedBy?: string;
  createdAt: string;
  decidedAt?: string;
}

export interface CreditStats {
  pending: number;
  accepted: number;
  rejected: number;
  total: number;
  averageDecisionSeconds: number | null;
}

export interface AccountStat {
  accountId: string;
  period: string;
  operationCount: number;
  totalDebit: number;
  totalCredit: number;
}

export interface OpsSummary {
  operationCount: number;
  totalDebit: number;
  totalCredit: number;
}

export interface BankAccount {
  id: string;
  balance: number;
  type: string;
  customerId: number;
}

export const STATUS_LABEL: Record<CreditStatus, string> = {
  EN_ATTENTE: 'En attente',
  ACCEPTEE: 'Acceptée',
  REFUSEE: 'Refusée',
};
