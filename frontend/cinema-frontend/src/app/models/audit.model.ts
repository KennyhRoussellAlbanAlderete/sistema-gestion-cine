export interface AuditLog {
  id: number;
  service: string;
  entity: string;
  entityId: string;
  action: string;       // CREATE, UPDATE, DELETE
  performedBy: string;
  details: string;
  occurredAt: string;
  recordedAt: string;
}
