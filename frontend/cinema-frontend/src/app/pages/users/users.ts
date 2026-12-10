import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { UserService } from '../../core/services/user.service';
import { AuthService } from '../../core/services/auth.service';
import { User, RegisterRequest } from '../../models/user.model';
import { RolPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [RolPipe, CommonModule, SidebarComponent, FormsModule],
  templateUrl: './users.html',
  styleUrl: './users.css'
})
export class UsersComponent implements OnInit {

  users: User[] = [];
  showModal  = false;
  isEditing  = false;
  alertMessage = '';
  alertType    = '';

  // Contadores cards
  totalAdmins   = 0;
  totalCashiers = 0;
  totalDoormen  = 0;
  totalClients  = 0;

  currentUser: RegisterRequest = this.emptyUser();
  editingId = 0;

  // Filtros tabla Personal
  selectedRole = 'TODOS';
  searchText   = '';

  // Búsqueda tabla Clientes
  clientSearch = '';


  isLoading = false;

  // ── Confirm modal ──
  showConfirm   = false;
  confirmTitle  = '';
  confirmMsg    = '';
  confirmIcon   = 'ti-alert-triangle';
  confirmAction : (() => void) | null = null;

  openConfirm(title: string, msg: string, action: () => void, icon = 'ti-alert-triangle'): void {
    this.confirmTitle  = title;
    this.confirmMsg    = msg;
    this.confirmAction = action;
    this.confirmIcon   = icon;
    this.showConfirm   = true;
  }
  closeConfirm(): void { this.showConfirm = false; this.confirmAction = null; }
  runConfirm()  : void { if (this.confirmAction) this.confirmAction(); this.closeConfirm(); }

  constructor(
    private userService: UserService,
    private authService: AuthService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void { this.loadUsers(); }

  loadUsers(): void {
    this.isLoading = true;
    this.userService.getAll().subscribe({
      next: (data) => {
        this.isLoading = false;
        this.users = data;
        this.totalAdmins   = data.filter(u => u.role === 'ADMIN').length;
        this.totalCashiers = data.filter(u => u.role === 'CASHIER').length;
        this.totalDoormen  = data.filter(u => u.role === 'DOORMAN').length;
        this.totalClients  = data.filter(u => u.role === 'CLIENT').length;
        this.cdr.detectChanges();
      },
      error: () => this.showAlert('Error al cargar usuarios', 'danger')
    });
  }

  // ── Tabla Personal (ADMIN / CASHIER / DOORMAN) ──────────────
  get staffUsers(): User[] {
    return this.users.filter(u => u.role !== 'CLIENT');
  }

  get filteredStaff(): User[] {
    return this.staffUsers.filter(u => {
      const matchRole   = this.selectedRole === 'TODOS' || u.role === this.selectedRole;
      const matchSearch = !this.searchText ||
        u.username.toLowerCase().includes(this.searchText.toLowerCase()) ||
        u.email.toLowerCase().includes(this.searchText.toLowerCase());
      return matchRole && matchSearch;
    });
  }

  // ── Tabla Clientes ──────────────────────────────────────────
  get filteredClients(): User[] {
    return this.users
      .filter(u => u.role === 'CLIENT')
      .filter(u => !this.clientSearch ||
        u.username.toLowerCase().includes(this.clientSearch.toLowerCase()) ||
        u.email.toLowerCase().includes(this.clientSearch.toLowerCase())
      );
  }

  emptyUser(): RegisterRequest {
    return { username: '', email: '', password: '', role: 'CASHIER' };
  }

  openModal(): void {
    this.isEditing  = false;
    this.editingId  = 0;
    this.currentUser = this.emptyUser();
    this.showModal  = true;
  }

  editUser(user: User): void {
    this.isEditing  = true;
    this.editingId  = user.id;
    this.currentUser = { username: user.username, email: user.email, password: '', role: user.role };
    this.showModal  = true;
  }

  closeModal(): void { this.showModal = false; }

  saveUser(): void {
    if (!this.currentUser.email) {
      this.showAlert('El email es obligatorio', 'danger'); return;
    }
    if (!this.isEditing && !this.currentUser.password) {
      this.showAlert('La contraseña es obligatoria', 'danger'); return;
    }

    if (this.isEditing) {
      this.userService.update(this.editingId, this.currentUser).subscribe({
        next: () => { this.showAlert('Usuario actualizado correctamente', 'success'); this.closeModal(); this.loadUsers(); },
        error: (err) => this.showAlert(err?.error?.error || 'Error al actualizar usuario', 'danger')
      });
    } else {
      this.userService.register(this.currentUser).subscribe({
        next: () => { this.showAlert('Usuario creado correctamente', 'success'); this.closeModal(); this.loadUsers(); },
        error: (err) => this.showAlert(err?.error?.error || 'Error al crear usuario', 'danger')
      });
    }
  }

  deleteUser(user: User): void {
    if (user.username === this.authService.getUsername()) {
      this.showAlert('No puedes eliminar tu propio usuario', 'danger'); return;
    }
    this.openConfirm(
      'Eliminar usuario',
      `¿Seguro que deseas eliminar al usuario "${user.username}"? Esta acción no se puede deshacer.`,
      () => this._doDeleteUser(user)
    );
  }
  _doDeleteUser(user: User): void {
    this.userService.delete(user.id).subscribe({
      next: () => { this.showAlert('Usuario eliminado correctamente', 'success'); this.loadUsers(); },
      error: (err) => this.showAlert(err?.error?.error || 'Error al eliminar usuario', 'danger')
    });
  }

  getAvatar(username: string): string { return username.charAt(0).toUpperCase(); }

  getBadgeClass(role: string): string {
    const badges: { [key: string]: string } = {
      'ADMIN': 'badge-primary', 'CASHIER': 'badge-info',
      'DOORMAN': 'badge-warning', 'CLIENT': 'badge-success'
    };
    return badges[role] || 'badge-info';
  }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType    = type;
    this.cdr.detectChanges();
    setTimeout(() => { this.alertMessage = ''; this.cdr.detectChanges(); }, 4000);
  }
}
