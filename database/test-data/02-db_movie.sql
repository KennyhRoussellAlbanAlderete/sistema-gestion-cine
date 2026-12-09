-- ============================================================
-- Cinema System — Datos de prueba: db_movie
-- Microservicio: movie-service
-- ============================================================
USE db_movies;

DELETE FROM movies WHERE title IN (
    'The Dark Knight', 'Interestelar', 'Coco',
    'John Wick 4', 'Spider-Man: Across the Spider-Verse'
);

INSERT INTO movies (id, title, genre, duration, description, status, image_url) VALUES
(1, 'The Dark Knight', 'Acción', 152,
   'Batman enfrenta al Joker en una batalla por el alma de Gotham.',
   'ACTIVE', 'https://image.tmdb.org/t/p/w500/qJ2tW6WMUDux911r6m7haRef0WH.jpg'),
(2, 'Interestelar', 'Ciencia Ficción', 169,
   'Un grupo de exploradores viaja a través de un agujero de gusano en busca de un nuevo hogar para la humanidad.',
   'ACTIVE', 'https://image.tmdb.org/t/p/w500/gEU2QniE6E77NI6lCU6MxlNBvIx.jpg'),
(3, 'Coco', 'Animación', 105,
   'Un niño viaja a la Tierra de los Muertos para descubrir la historia de su familia.',
   'ACTIVE', 'https://image.tmdb.org/t/p/w500/gGEsBPAijhVUFoiNpgZXqRVWJt2.jpg'),
(4, 'John Wick 4', 'Acción', 169,
   'John Wick descubre un camino para derrotar a la Alta Cúpula.',
   'ACTIVE', 'https://image.tmdb.org/t/p/w500/vZloFAK7NmvMGKE7VkF5UHaz0I.jpg'),
(5, 'Spider-Man: Across the Spider-Verse', 'Animación', 140,
   'Miles Morales viaja a través del multiverso junto a Gwen Stacy.',
   'ACTIVE', 'https://image.tmdb.org/t/p/w500/8Vt6mWEReuy4Of61Lnj5Xj704m8.jpg');

-- Asegurar que el AUTO_INCREMENT continúe después de los IDs fijos
ALTER TABLE movies AUTO_INCREMENT = 6;

SELECT id, title, genre, duration, status FROM movies ORDER BY id;
