-- Só para testes: a primeira instrução é válida e a segunda falha; nada pode ficar gravado.
CREATE TABLE should_be_rolled_back (id INTEGER PRIMARY KEY);
INSERT INTO table_that_does_not_exist VALUES (1);
