-- Adiciona o gestor de pedidos responsável sem apagar os dados existentes.
-- Pode ser executado mais de uma vez.

ALTER TABLE pedido
    ADD COLUMN IF NOT EXISTS id_gestor_responsavel INT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_pedido_gestor_responsavel') THEN
        ALTER TABLE pedido
            ADD CONSTRAINT fk_pedido_gestor_responsavel
            FOREIGN KEY (id_gestor_responsavel) REFERENCES usuario(id_usuario);
    END IF;
END $$;