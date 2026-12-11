import { Injectable } from '@angular/core';
import { clave } from '../demo/modo';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { tap } from 'rxjs/operators';
import { LoginRequest, LoginResponse, RegisterRequest,
         ForgotPasswordRequest, ResetPasswordRequest, User } from '../../models/user.model';
import { API_URL } from '../api';

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private apiUrl = API_URL;

  constructor(private http: HttpClient) {}

  login(request: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.apiUrl}/auth/login`, request)
      .pipe(
        tap(response => {
          localStorage.setItem(clave('token'), response.token);
          localStorage.setItem(clave('username'), response.username);
          localStorage.setItem(clave('role'), response.role);
        })
      );
  }

  register(request: RegisterRequest): Observable<User> {
    return this.http.post<User>(`${this.apiUrl}/auth/register`, request);
  }

  forgotPassword(request: ForgotPasswordRequest): Observable<any> {
    return this.http.post(`${this.apiUrl}/auth/forgot-password`, request);
  }

  resetPassword(request: ResetPasswordRequest): Observable<any> {
    return this.http.post(`${this.apiUrl}/auth/reset-password`, request);
  }

  logout(): Observable<any> {
    return this.http.post(`${this.apiUrl}/auth/logout`, {}).pipe(
      tap({
        next: () => this.clearLocalSession(),
        error: () => this.clearLocalSession()
      })
    );
  }

  clearLocalSession(): void {
    localStorage.removeItem(clave('token'));
    localStorage.removeItem(clave('username'));
    localStorage.removeItem(clave('role'));
  }

  getToken(): string | null {
    return localStorage.getItem(clave('token'));
  }

  getUsername(): string {
    return localStorage.getItem(clave('username')) || '';
  }

  getRole(): string {
    return localStorage.getItem(clave('role')) || '';
  }

  isLoggedIn(): boolean {
    return !!this.getToken();
  }

  isAdmin(): boolean {
    return this.getRole() === 'ROLE_ADMIN';
  }
}