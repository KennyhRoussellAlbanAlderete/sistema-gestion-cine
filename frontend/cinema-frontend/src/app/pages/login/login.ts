import { Component, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { LoginRequest } from '../../models/user.model';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './login.html',
  styleUrl: './login.css'
})
export class LoginComponent {
  showPassword = false;
  showNewPwd = false;
  showConfPwd = false;

  credentials: LoginRequest = {
    username: '',
    password: ''
  };

  errorMessage: string = '';
  loading: boolean = false;

  // ───── Recuperación de contraseña ─────
  showForgotPassword: boolean = false;
  forgotStep: 'request' | 'reset' = 'request';
  forgotEmail: string = '';
  resetCode: string = '';
  newPassword: string = '';
  confirmNewPassword: string = '';
  forgotMessage: string = '';
  forgotMessageType: string = '';

  constructor(
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {
    // Si ya esta logueado redirigir al dashboard
    if (this.authService.isLoggedIn()) {
      const r0 = this.authService.getRole();
      if (r0 === 'ROLE_DOORMAN')  this.router.navigate(['/access']);
      else if (r0 === 'ROLE_CASHIER') this.router.navigate(['/tickets']);
      else this.router.navigate(['/dashboard']);
    }
  }

  login(): void {
    if (!this.credentials.username || !this.credentials.password) {
      this.errorMessage = 'Completa todos los campos';
      return;
    }

    this.loading = true;
    this.errorMessage = '';

    this.authService.login(this.credentials).subscribe({
      next: (response) => {
        this.loading = false;
        const role = response.role;
        if (role === 'ROLE_DOORMAN') {
          this.router.navigate(['/access']);
        } else if (role === 'ROLE_CASHIER') {
          this.router.navigate(['/tickets']);
        } else if (role === 'ROLE_CLIENT' || !role) {
          this.authService.clearLocalSession();
          this.errorMessage = 'No tienes permisos para acceder al panel administrativo.';
        } else {
          this.router.navigate(['/dashboard']);
        }
      },
      error: (error) => {
        this.loading = false;
        this.errorMessage = 'Usuario o contraseña incorrectos';
      }
    });
  }

  // ───── Recuperación de contraseña ─────
  openForgotPassword(): void {
    this.showForgotPassword = true;
    this.forgotStep = 'request';
    this.forgotEmail = '';
    this.resetCode = '';
    this.newPassword = '';
    this.confirmNewPassword = '';
    this.forgotMessage = '';
  }

  closeForgotPassword(): void {
    this.showForgotPassword = false;
  }

  requestResetCode(): void {
    if (!this.forgotEmail) {
      this.showForgotAlert('Ingresa tu correo', 'danger');
      return;
    }

    this.loading = true;
    this.authService.forgotPassword({ email: this.forgotEmail }).subscribe({
      next: () => {
        this.loading = false;
        this.forgotStep = 'reset';
        this.showForgotAlert(
          'Si el correo está registrado, recibirás un código', 'success');
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.showForgotAlert('Error al solicitar el código', 'danger');
      }
    });
  }

  confirmResetPassword(): void {
    if (!this.resetCode || !this.newPassword) {
      this.showForgotAlert('Completa todos los campos', 'danger');
      return;
    }

    if (this.newPassword !== this.confirmNewPassword) {
      this.showForgotAlert('Las contraseñas no coinciden', 'danger');
      return;
    }

    this.loading = true;
    this.authService.resetPassword({
      email: this.forgotEmail,
      code: this.resetCode,
      newPassword: this.newPassword
    }).subscribe({
      next: () => {
        this.loading = false;
        this.closeForgotPassword();
        this.errorMessage = '';
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.loading = false;
        const msg = err.error?.message || 'Código inválido o expirado';
        this.showForgotAlert(msg, 'danger');
      }
    });
  }

  showForgotAlert(message: string, type: string): void {
    this.forgotMessage = message;
    this.forgotMessageType = type;
    this.cdr.detectChanges();
    setTimeout(() => {
      this.forgotMessage = '';
      this.cdr.detectChanges();
    }, 4000);
  }

  onEnter(event: KeyboardEvent): void {
    if (event.key === 'Enter') this.login();
  }
}