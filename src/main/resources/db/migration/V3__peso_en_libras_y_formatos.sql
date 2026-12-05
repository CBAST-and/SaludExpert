-- V3: el peso se captura en libras y se endurecen los formatos.
--  * peso pasa a llamarse peso_lb para que la unidad quede explicita.
--  * cedula: 11 digitos. telefono: 10 digitos (formato dominicano).
--    La aplicacion guarda ambos sin guiones ni espacios.
ALTER TABLE pacientes DROP CONSTRAINT ck_pacientes_peso;
ALTER TABLE pacientes CHANGE COLUMN peso peso_lb DECIMAL(6,2) NULL;
ALTER TABLE pacientes ADD CONSTRAINT ck_pacientes_peso_lb CHECK (peso_lb IS NULL OR peso_lb BETWEEN 1 AND 700);

ALTER TABLE pacientes ADD CONSTRAINT ck_pacientes_cedula CHECK (cedula REGEXP '^[0-9]{11}$');
ALTER TABLE pacientes ADD CONSTRAINT ck_pacientes_telefono CHECK (telefono REGEXP '^[0-9]{10}$');
ALTER TABLE doctores ADD CONSTRAINT ck_doctores_cedula CHECK (cedula REGEXP '^[0-9]{11}$');
ALTER TABLE doctores ADD CONSTRAINT ck_doctores_telefono CHECK (telefono REGEXP '^[0-9]{10}$');
ALTER TABLE recepcionistas ADD CONSTRAINT ck_recepcionistas_cedula CHECK (cedula REGEXP '^[0-9]{11}$');
ALTER TABLE recepcionistas ADD CONSTRAINT ck_recepcionistas_telefono CHECK (telefono REGEXP '^[0-9]{10}$');
