/**
 * Base de la API. Es relativa para que funcione igual:
 * - en Docker, donde nginx reenvía /api al api-gateway, y
 * - en desarrollo con `ng serve`, que la reenvía con proxy.conf.json.
 * Así no hay URLs de localhost escritas en el código ni problemas de CORS.
 */
export const API_URL = '/api';
