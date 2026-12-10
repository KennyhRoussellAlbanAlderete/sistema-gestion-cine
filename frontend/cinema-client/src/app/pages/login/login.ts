import { Component, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { MovieService } from '../../core/services/movie.service';
import { PosterComponent } from '../../shared/poster/poster';
import { Movie } from '../../models/movie.model';
import { LoginRequest, RegisterRequest } from '../../models/user.model';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, PosterComponent],
  templateUrl: './login.html',
  styleUrl: './login.css'
})
export class LoginComponent {
  showLoginPwd = false;
  showRegPwd = false;

  activeTab: string = 'login';
  loading: boolean = false;
  alertMessage: string = '';
  alertType: string = '';

  loginData: LoginRequest = {
    username: '',
    password: ''
  };

  registerData: RegisterRequest = {
    username: '',
    email: '',
    password: '',
    role: 'ROLE_CLIENT'
  };

  confirmPassword: string = '';

  /** Pósters de la cartelera para el fondo (la cartelera es pública). */
  muro: Movie[] = [];

  constructor(
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef,
    movieService: MovieService
  ) {
    if (this.authService.isLoggedIn()) {
      this.router.navigate(['/home']);
    }
    movieService.getActive().subscribe({
      next: (movies) => {
        // Se repite la cartelera hasta llenar el muro
        this.muro = movies.length ? Array.from({ length: 18 }, (_, i) => movies[i % movies.length]) : [];
        this.cdr.detectChanges();
      },
      error: () => {}
    });
  }

  setTab(tab: string): void {
    this.activeTab = tab;
    this.alertMessage = '';
  }

  login(): void {
    if (!this.loginData.username || !this.loginData.password) {
      this.showAlert('Completa todos los campos', 'danger');
      return;
    }

    this.loading = true;
    this.authService.login(this.loginData).subscribe({
      next: () => {
        this.loading = false;
        this.router.navigate(['/home']);
      },
      error: () => {
        this.loading = false;
        this.showAlert('Usuario o contraseña incorrectos', 'danger');
      }
    });
  }

  register(): void {
    if (!this.registerData.username ||
        !this.registerData.email ||
        !this.registerData.password) {
      this.showAlert('Completa todos los campos', 'danger');
      return;
    }

    if (this.registerData.password !== this.confirmPassword) {
      this.showAlert('Las contraseñas no coinciden', 'danger');
      return;
    }

    this.loading = true;
    this.authService.register(this.registerData).subscribe({
      next: () => {
        this.loading = false;
        this.showAlert('Cuenta creada. Inicia sesión', 'success');
        this.activeTab = 'login';
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.showAlert('Error al crear cuenta', 'danger');
      }
    });
  }

  onEnter(event: KeyboardEvent): void {
    if (event.key === 'Enter') {
      this.activeTab === 'login' ? this.login() : this.register();
    }
  }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType = type;
    this.cdr.detectChanges();
    setTimeout(() => {
      this.alertMessage = '';
      this.cdr.detectChanges();
    }, 4000);
  }
}