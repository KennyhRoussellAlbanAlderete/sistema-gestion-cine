import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { AccessLog, AccessRequest } from '../../models/access.model';

@Injectable({
  providedIn: 'root'
})
export class AccessService {

  private apiUrl = 'http://localhost:8080/api/access';

  constructor(private http: HttpClient) {}

  getAll(): Observable<AccessLog[]> {
    return this.http.get<AccessLog[]>(this.apiUrl);
  }

  getById(id: number): Observable<AccessLog> {
    return this.http.get<AccessLog>(`${this.apiUrl}/${id}`);
  }

  validate(request: AccessRequest): Observable<AccessLog> {
    return this.http.post<AccessLog>(
      `${this.apiUrl}/validate`, request);
  }

  delete(id: number): Observable<string> {
    return this.http.delete(`${this.apiUrl}/${id}`,
      { responseType: 'text' });
  }
}