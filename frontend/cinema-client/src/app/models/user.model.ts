export interface User {
  id: number;
  username: string;
  email: string;
  role: string;
  enabled: boolean;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  token: string;
  username: string;
  userId: number;
  role: string;
  message: string;
}

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
  role: string;
}