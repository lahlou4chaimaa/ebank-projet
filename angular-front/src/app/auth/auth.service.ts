import { Injectable, computed, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { KEYCLOAK } from '../env';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly kc = new Keycloak({
    url: KEYCLOAK.url,
    realm: KEYCLOAK.realm,
    clientId: KEYCLOAK.clientId,
  });

  readonly username = signal('');
  readonly roles = signal<string[]>([]);
  readonly isClient = computed(() => this.roles().includes('CLIENT'));
  readonly isAdvisor = computed(() => this.roles().includes('CONSEILLER'));

  /** Appelé au démarrage : redirige vers Keycloak si l'utilisateur n'est pas connecté (OIDC + PKCE). */
  async init(): Promise<void> {
    await this.kc.init({ onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false });
    const token = this.kc.tokenParsed as { preferred_username?: string; realm_access?: { roles?: string[] } } | undefined;
    this.username.set(token?.preferred_username ?? '');
    this.roles.set(token?.realm_access?.roles ?? []);
  }

  async token(): Promise<string | undefined> {
    try {
      await this.kc.updateToken(30);
    } catch {
      await this.kc.login();
    }
    return this.kc.token;
  }

  logout(): void {
    void this.kc.logout({ redirectUri: window.location.origin });
  }
}
