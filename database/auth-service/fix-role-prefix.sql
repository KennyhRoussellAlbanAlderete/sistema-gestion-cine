-- ============================================================
-- Cinema System — Corrección de datos: db_auth
-- Microservicio: auth-service
-- ============================================================
-- Problema: el frontend admin guardaba roles CON el prefijo
-- "ROLE_" (ej. 'ROLE_ADMIN'), pero el backend
-- (UserDetailsServiceImpl) ya antepone "ROLE_" al construir el
-- JWT en cada login. Esto generaba un doble prefijo
-- ("ROLE_ROLE_ADMIN") y rompía la verificación de roles.
--
-- Este script normaliza los datos existentes para que la
-- columna `role` quede SIN prefijo (ADMIN, CASHIER, DOORMAN,
-- CLIENT), que es la convención correcta y la que ya espera
-- UserDetailsServiceImpl.
-- ============================================================

USE db_auth;

-- Verificar el estado actual antes de corregir (opcional)
SELECT id, username, role FROM users WHERE role LIKE 'ROLE_%';

-- Quitar el prefijo "ROLE_" de cualquier valor que lo tenga
UPDATE users
SET role = REPLACE(role, 'ROLE_', '')
WHERE role LIKE 'ROLE_%';

-- Verificar el resultado
SELECT id, username, role FROM users;
