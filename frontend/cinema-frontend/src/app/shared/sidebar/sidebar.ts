import { clave } from '../../core/demo/modo';
import { Component, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { RolPipe } from '../pipes/formato';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RolPipe, CommonModule, RouterModule],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.css'
})
export class SidebarComponent implements OnInit, OnDestroy {

  username: string = '';
  role: string = '';
  avatar: string = '';
  showLogoutConfirm = false;

  // ── Contador JWT ──
  tokenTimeLeft: number = 0;
  tokenWarning: boolean = false;
  private tokenTimer: any;

  // ── Getters de rol (3 roles reales) ──
  get isAdmin():   boolean { return this.role === 'ROLE_ADMIN'; }
  get isCashier(): boolean { return this.role === 'ROLE_CASHIER'; }
  get isDoorman(): boolean { return this.role === 'ROLE_DOORMAN'; }

  get tokenTimeFormatted(): string {
    const m = Math.floor(this.tokenTimeLeft / 60);
    const s = this.tokenTimeLeft % 60;
    return `${m}:${s.toString().padStart(2, '0')}`;
  }

  constructor(
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.username = this.authService.getUsername();
    this.role     = this.authService.getRole();
    this.avatar   = this.username.charAt(0).toUpperCase();
    this.startTokenTimer();
  }

  ngOnDestroy(): void {
    if (this.tokenTimer) clearInterval(this.tokenTimer);
  }

  startTokenTimer(): void {
    this.updateTokenTime();
    this.tokenTimer = setInterval(() => {
      this.updateTokenTime();
      this.cdr.detectChanges();   // forzar actualización en cada tick
    }, 1000);
  }

  updateTokenTime(): void {
    const token = localStorage.getItem(clave('token'));
    if (!token) { this.tokenTimeLeft = 0; return; }
    try {
      const payload    = JSON.parse(atob(token.split('.')[1]));
      const now        = Math.floor(Date.now() / 1000);
      this.tokenTimeLeft  = Math.max(0, payload.exp - now);
      this.tokenWarning   = this.tokenTimeLeft < 300;
    } catch { this.tokenTimeLeft = 0; }
  }

  /** Menú lateral desplegable en celular. */
  menuAbierto = false;

  openLogoutConfirm(): void  { this.showLogoutConfirm = true; }
  closeLogoutConfirm(): void { this.showLogoutConfirm = false; }

  confirmLogout(): void {
    this.showLogoutConfirm = false;
    this.authService.logout().subscribe({
      next:  () => this.router.navigate(['/login']),
      error: () => this.router.navigate(['/login'])
    });
  }
}
