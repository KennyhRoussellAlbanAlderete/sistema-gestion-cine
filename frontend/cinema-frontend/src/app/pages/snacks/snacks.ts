import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SnackService } from '../../core/services/snack.service';
import { UserService } from '../../core/services/user.service';
import { SaleService } from '../../core/services/sale.service';
import { SnackProduct, SnackOrder,
         SnackOrderRequest,
         SnackOrderItemRequest } from '../../models/snack.model';
import { User } from '../../models/user.model';
import { EstadoPipe } from '../../shared/pipes/formato';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-snacks',
  standalone: true,
  imports: [EstadoPipe, CommonModule, SidebarComponent, FormsModule],
  templateUrl: './snacks.html',
  styleUrl: './snacks.css'
})
export class SnacksComponent implements OnInit {
  /** Acciones destructivas solo para administradores (el backend también lo exige). */
  readonly esAdmin = inject(AuthService).isAdmin();


  products: SnackProduct[] = [];
  orders: SnackOrder[] = [];
  users: User[] = [];
  showProductModal: boolean = false;
  showOrderModal: boolean = false;
  isEditing: boolean = false;
  alertMessage: string = '';
  alertType: string = '';
  currentProduct: SnackProduct = this.emptyProduct();
  orderRequest: SnackOrderRequest = { userId: 0, username: '', items: [] };
  orderItems: SnackOrderItemRequest[] = [{ productId: 0, quantity: 1 }];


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
    private snackService: SnackService,
    private userService: UserService,
    private saleService: SaleService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadProducts();
    this.loadOrders();
  }

  loadProducts(): void {
    this.isLoading = true;
    this.snackService.getAllProducts().subscribe({
      next: (data) => {
        this.isLoading = false;
        this.products = data;
        this.cdr.detectChanges();
      },
      error: () => this.showAlert('Error al cargar productos', 'danger')
    });
  }

  loadOrders(): void {
    this.snackService.getAllOrders().subscribe({
      next: (data) => {
        this.orders = data;
        this.cdr.detectChanges();
      },
      error: () => this.showAlert('Error al cargar órdenes', 'danger')
    });
  }

  emptyProduct(): SnackProduct {
    return {
      id: 0, name: '', description: '',
      price: 0, stock: 0, category: 'BEBIDA', status: 'ACTIVE'
    };
  }

  openProductModal(): void {
    this.isEditing = false;
    this.currentProduct = this.emptyProduct();
    this.showProductModal = true;
  }

  editProduct(product: SnackProduct): void {
    this.isEditing = true;
    this.currentProduct = { ...product };
    this.showProductModal = true;
  }

  closeProductModal(): void {
    this.showProductModal = false;
  }

  saveProduct(): void {
    if (!this.currentProduct.name ||
        !this.currentProduct.price ||
        !this.currentProduct.stock) {
      this.showAlert('Nombre, precio y stock son obligatorios', 'danger');
      return;
    }

    if (this.isEditing) {
      this.snackService.updateProduct(
          this.currentProduct.id, this.currentProduct).subscribe({
        next: () => {
          this.showAlert('Producto actualizado correctamente', 'success');
          this.closeProductModal();
          this.loadProducts();
        },
        error: (err) => this.showAlert(err?.error?.error || 'Error al actualizar', 'danger')
      });
    } else {
      this.snackService.createProduct(this.currentProduct).subscribe({
        next: () => {
          this.showAlert('Producto creado correctamente', 'success');
          this.closeProductModal();
          this.loadProducts();
        },
        error: (err) => this.showAlert(err?.error?.error || 'Error al crear producto', 'danger')
      });
    }
  }

  deleteProduct(id: number): void {
    this.openConfirm(
      'Eliminar producto',
      '¿Seguro que deseas eliminar este producto de la dulcería?',
      () => this._doDeleteProduct(id)
    );
  }
  _doDeleteProduct(id: number): void {
    this.snackService.deleteProduct(id).subscribe({
      next: () => {
        this.showAlert('Producto eliminado correctamente', 'success');
        this.loadProducts();
      },
      error: (err) => this.showAlert(err?.error?.error || 'Error al eliminar', 'danger')
    });
  }

  openOrderModal(): void {
    this.userService.getAll().subscribe({
      next: (data) => {
        this.users = data;
        this.orderRequest.userId = data.length > 0 ? data[0].id : 0;
        this.cdr.detectChanges();
      }
    });
    this.orderItems = [{ productId: this.products[0]?.id || 0, quantity: 1 }];
    this.showOrderModal = true;
  }

  closeOrderModal(): void {
    this.showOrderModal = false;
  }

  addOrderItem(): void {
    this.orderItems.push({
      productId: this.products[0]?.id || 0, quantity: 1
    });
  }

  removeOrderItem(index: number): void {
    this.orderItems.splice(index, 1);
  }

  saveOrder(): void {
    if (!this.orderItems.length) {
      this.showAlert('Agrega al menos un producto', 'danger');
      return;
    }

    const selectedUser = this.users.find(
      u => Number(u.id) === Number(this.orderRequest.userId));

    if (!selectedUser) {
      this.showAlert('Selecciona un usuario válido', 'danger');
      return;
    }

    const request: SnackOrderRequest = {
      userId: Number(this.orderRequest.userId),
      username: selectedUser.username,
      items: this.orderItems.map(item => ({
        productId: Number(item.productId),
        quantity: Number(item.quantity)
      }))
    };

    this.snackService.createOrder(request).subscribe({
      next: (order) => {
        // Consolidar la compra: una orden de dulcería por sí sola
        // no se considera vendida hasta que exista una venta que
        // la referencie. Aquí se crea esa venta de forma
        // independiente (sin boletos), usando al mismo usuario
        // seleccionado como cliente y cajero.
        this.saleService.create({
          userId: Number(this.orderRequest.userId),
          username: selectedUser.username,
          cashierId: Number(this.orderRequest.userId),
          cashierName: selectedUser.username,
          ticketIds: [],
          snackOrderId: order.id
        }).subscribe({
          next: () => {
            this.showAlert(
              'Orden creada y venta registrada correctamente', 'success');
            this.closeOrderModal();
            this.loadOrders();
            this.loadProducts();
          },
          error: () => this.showAlert(
            'Orden creada, pero no se pudo registrar la venta', 'danger')
        });
      },
      error: (err) => this.showAlert(err?.error?.error || 'Error al crear orden', 'danger')
    });
  }

  cancelOrder(id: number): void {
    this.openConfirm(
      'Cancelar orden',
      '¿Seguro que deseas cancelar esta orden de dulcería?',
      () => this._doCancelOrder(id),
      'ti-ban'
    );
  }
  _doCancelOrder(id: number): void {
    this.snackService.cancelOrder(id).subscribe({
      next: () => {
        this.showAlert('Orden cancelada correctamente', 'success');
        this.loadOrders();
        this.loadProducts();
      },
      error: (err) => this.showAlert(err?.error?.error || 'Error al cancelar orden', 'danger')
    });
  }

  deleteOrder(id: number): void {
    this.openConfirm(
      'Eliminar orden',
      '¿Seguro que deseas eliminar esta orden? Esta acción es irreversible.',
      () => this._doDeleteOrder(id)
    );
  }
  _doDeleteOrder(id: number): void {
    this.snackService.deleteOrder(id).subscribe({
      next: () => {
        this.showAlert('Orden eliminada correctamente', 'success');
        this.loadOrders();
      },
      error: (err) => this.showAlert(err?.error?.error || 'Error al eliminar orden', 'danger')
    });
  }

  getStockBadge(stock: number): string {
    return stock > 10 ? 'badge-success' : 'badge-danger';
  }

  getBadgeClass(status: string): string {
    const badges: { [key: string]: string } = {
      'ACTIVE': 'badge-success', 'INACTIVE': 'badge-danger',
      'COMPLETED': 'badge-success', 'CANCELLED': 'badge-danger',
      'PENDING': 'badge-warning'
    };
    return badges[status] || 'badge-info';
  }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType = type;
    setTimeout(() => {
      this.alertMessage = '';
      this.cdr.detectChanges();
    }, 4000);
  }
}