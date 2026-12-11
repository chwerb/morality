/** Mirrors the Spring Boot authentication DTOs. Passwords are never retained in state. */
export interface Account {
  id: string;
  email: string;
  displayName: string;
  role: 'WRITER' | 'READER';
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest extends LoginRequest {
  displayName: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: Account;
}
