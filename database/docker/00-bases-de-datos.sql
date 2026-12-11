-- Se ejecuta una sola vez, la primera vez que arranca el contenedor de MySQL.
-- Las tablas las crea cada microservicio (Hibernate, ddl-auto=update).
CREATE DATABASE IF NOT EXISTS db_auth;
CREATE DATABASE IF NOT EXISTS db_movies;
CREATE DATABASE IF NOT EXISTS db_showings;
CREATE DATABASE IF NOT EXISTS db_tickets;
CREATE DATABASE IF NOT EXISTS db_snacks;
CREATE DATABASE IF NOT EXISTS db_sales;
CREATE DATABASE IF NOT EXISTS db_access;
CREATE DATABASE IF NOT EXISTS db_audit;
CREATE DATABASE IF NOT EXISTS db_payments;
