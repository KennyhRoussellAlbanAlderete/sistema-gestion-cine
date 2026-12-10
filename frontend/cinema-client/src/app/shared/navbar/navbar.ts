import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './navbar.html',
  styleUrl: './navbar.css'
})
export class NavbarComponent implements OnInit {

  isLoggedIn: boolean = false;
  username: string = '';
  avatar: string = '';

  showLogoutConfirm = false;
  /** Menú desplegable en celular. */
  menuAbierto = false;

  constructor(
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void { this.loadUser(); }

  loadUser(): void {
    this.isLoggedIn = this.authService.isLoggedIn();
    this.username   = this.authService.getUsername();
    this.avatar     = this.username.charAt(0).toUpperCase();
    this.cdr.detectChanges();
  }

  openLogoutConfirm(): void  { this.showLogoutConfirm = true; }
  closeLogoutConfirm(): void { this.showLogoutConfirm = false; }

  confirmLogout(): void {
    this.showLogoutConfirm = false;
    this.authService.logout().subscribe({
      next: () => { this.router.navigate(['/home']); this.loadUser(); },
      error: () => { this.router.navigate(['/home']); this.loadUser(); }
    });
  }
}
