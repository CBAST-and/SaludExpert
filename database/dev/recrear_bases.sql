-- ============================================================================
-- Recrea desde cero las bases de DESARROLLO y de PRUEBAS. BORRA TODO lo que haya en ellas.
--
-- Uso (pide la contraseña de root):   mysql -u root -p < database/dev/recrear_bases.sql
--
-- Antes de ejecutarlo, cambia la contraseña de 'saludxpert' (mas abajo) y ponla tambien en
-- config/application.local.properties. No uses este script en un servidor real.
-- Las tablas se crean solas al arrancar la aplicacion (o con: mvn compile exec:java@migrate).
-- ============================================================================

DROP DATABASE IF EXISTS saludxpert;
DROP DATABASE IF EXISTS saludxpert_test;

CREATE DATABASE saludxpert      CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE saludxpert_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'saludxpert'@'localhost' IDENTIFIED BY 'CAMBIA-ESTA-CONTRASEÑA';
GRANT ALL PRIVILEGES ON saludxpert.*      TO 'saludxpert'@'localhost';
GRANT ALL PRIVILEGES ON saludxpert_test.* TO 'saludxpert'@'localhost';
FLUSH PRIVILEGES;
