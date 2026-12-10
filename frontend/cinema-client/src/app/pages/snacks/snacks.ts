import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { SnackService } from '../../core/services/snack.service';
import { AuthService } from '../../core/services/auth.service';
import { UserService } from '../../core/services/user.service';
import { SaleService } from '../../core/services/sale.service';
import { SnackProduct, SnackOrderItemRequest } from '../../models/snack.model';

@Component({
  selector: 'app-snacks',
  standalone: true,
  imports: [CommonModule, RouterModule, NavbarComponent],
  templateUrl: './snacks.html',
  styleUrl: './snacks.css'
})
export class SnacksComponent implements OnInit {

  products: SnackProduct[] = [];
  cart: { product: SnackProduct; quantity: number }[] = [];
  selectedCategory: string = 'TODOS';
  categories: string[] = ['TODOS', 'BEBIDA', 'COMIDA', 'DULCE', 'COMBO'];
  loading: boolean = true;
  ordering: boolean = false;
  alertMessage: string = '';
  alertType: string = '';

  constructor(
    private snackService: SnackService,
    private authService: AuthService,
    private userService: UserService,
    private saleService: SaleService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadProducts();
  }

  loadProducts(): void {
    this.snackService.getActiveProducts().subscribe({
      next: (data) => {
        this.products = data;
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  get filteredProducts(): SnackProduct[] {
    if (this.selectedCategory === 'TODOS') return this.products;
    return this.products.filter(
      p => p.category === this.selectedCategory);
  }

  setCategory(category: string): void {
    this.selectedCategory = category;
  }

  getQuantityInCart(productId: number): number {
    const item = this.cart.find(c => c.product.id === productId);
    return item ? item.quantity : 0;
  }

  addToCart(product: SnackProduct): void {
    const item = this.cart.find(c => c.product.id === product.id);
    if (item) {
      item.quantity++;
    } else {
      this.cart.push({ product, quantity: 1 });
    }
    this.cdr.detectChanges();
  }

  removeFromCart(product: SnackProduct): void {
    const item = this.cart.find(c => c.product.id === product.id);
    if (item) {
      item.quantity--;
      if (item.quantity === 0) {
        this.cart = this.cart.filter(
          c => c.product.id !== product.id);
      }
    }
    this.cdr.detectChanges();
  }

  get cartTotal(): number {
    return this.cart.reduce(
      (total, item) => total + item.product.price * item.quantity, 0);
  }

  get cartCount(): number {
    return this.cart.reduce((total, item) => total + item.quantity, 0);
  }

  /** Ícono y nombre visible de cada categoría (el backend guarda el código en mayúsculas). */
  readonly categoriaInfo: Record<string, { icono: string; nombre: string }> = {
    TODOS:  { icono: 'ti-layout-grid', nombre: 'Todo' },
    BEBIDA: { icono: 'ti-cup', nombre: 'Bebidas' },
    COMIDA: { icono: 'ti-bowl', nombre: 'Comida' },
    DULCE:  { icono: 'ti-candy', nombre: 'Dulces' },
    COMBO:  { icono: 'ti-paper-bag', nombre: 'Combos' },
  };

  info(categoria: string) {
    return this.categoriaInfo[categoria] ?? { icono: 'ti-tools-kitchen-2', nombre: categoria };
  }

  placeOrder(): void {
    if (!this.authService.isLoggedIn()) {
      this.showAlert(
        'Debes iniciar sesión para hacer un pedido', 'danger');
      return;
    }

    if (this.cart.length === 0) {
      this.showAlert('Agrega productos al carrito', 'danger');
      return;
    }

    this.ordering = true;

    const username = this.authService.getUsername();

    const items: SnackOrderItemRequest[] = this.cart.map(c => ({
      productId: c.product.id,
      quantity: c.quantity
    }));

    // Resolver el userId real del usuario logueado (auth-service)
    this.userService.getByUsername(username).subscribe({
      next: (user) => {
        this.snackService.createOrder({
          userId: user.id,
          username: username,
          items
        }).subscribe({
          next: (order) => {
            // Consolidar la compra: el cliente es su propio
            // cajero en una compra de autoservicio sin boletos
            this.saleService.create({
              userId: user.id,
              username: username,
              cashierId: user.id,
              cashierName: username,
              ticketIds: [],
              snackOrderId: order.id
            }).subscribe({
              next: () => {
                this.ordering = false;
                this.cart = [];
                this.showAlert(
                  'Pedido pagado. Recógelo en dulcería mostrando su QR en Mis boletos.', 'success');
                this.loadProducts();
              },
              error: (err) => {
                this.ordering = false;
                // El pago no se registró: se cancela el pedido para devolver el stock.
                this.snackService.cancelOrder(order.id).subscribe({ error: () => {} });
                this.showAlert(err?.error?.error || 'No se pudo completar el pago. Tu pedido no se cobró.', 'danger');
              }
            });
          },
          error: (err) => {
            this.ordering = false;
            this.showAlert(err?.error?.error || 'No se pudo crear el pedido. Inténtalo de nuevo.', 'danger');
          }
        });
      },
      error: () => {
        this.ordering = false;
        this.showAlert('Error al obtener datos del usuario', 'danger');
      }
    });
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