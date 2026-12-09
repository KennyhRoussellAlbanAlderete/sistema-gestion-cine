-- ============================================================
-- Cinema System — Datos de prueba: db_auth
-- Microservicio: auth-service
-- ============================================================
-- IMPORTANTE: ejecutar DESPUÉS de levantar auth-service al
-- menos una vez (para que Hibernate cree las tablas).
--
-- Contraseña para TODOS los usuarios de prueba: cinema123
-- (hash BCrypt real, válido para iniciar sesión en el sistema)
-- ============================================================

USE db_auth;

-- Limpiar datos previos de prueba (idempotente)
DELETE FROM users WHERE username IN (
    'admin', 'cajero1', 'cajero2', 'portero1', 'portero2',
    'cliente1', 'cliente2', 'cliente3'
);

INSERT INTO users (username, password, email, role, enabled) VALUES
('admin',     '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'admin@cinema.com',     'ADMIN',   true),
('cajero1',   '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cajero1@cinema.com',   'CASHIER', true),
('cajero2',   '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cajero2@cinema.com',   'CASHIER', true),
('portero1',  '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'portero1@cinema.com',  'DOORMAN', true),
('portero2',  '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'portero2@cinema.com',  'DOORMAN', true),
('cliente1',  '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cliente1@gmail.com',   'CLIENT',  true),
('cliente2',  '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cliente2@gmail.com',   'CLIENT',  true),
('cliente3',  '$2b$10$66BhNwz6LqP0My8o9fbETOiJosWLvidyz2oN5Rl7Nz7m8NVI/xJjK', 'cliente3@gmail.com',   'CLIENT',  true);

-- Verificar
SELECT id, username, email, role, enabled FROM users ORDER BY id;
