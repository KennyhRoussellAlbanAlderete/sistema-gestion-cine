import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_URL } from '../api';

@Injectable({ providedIn: 'root' })
export class UserService {

  private apiUrl = `${API_URL}/auth/users`;

  constructor(private http: HttpClient) {}

  getByUsername(username: string): Observable<any> {
    return this.http.get<any>(
      `${this.apiUrl}/by-username/${username}`);
  }
}