-- =====================================================================
-- InovaTech - Migração: solicitação de edição com alteração estruturada
-- =====================================================================
-- Para bancos criados com uma versão anterior do inovatech.sql, sem apagar os dados.
-- Adiciona à solicitacao_edicao a troca de prato de um item (id_item -> id_prato_novo)
-- e o novo nome do cliente (nome_comanda_nova), aplicados quando o Gestor aceita a solicitação.
-- Pode ser executado mais de uma vez.

ALTER TABLE solicitacao_edicao
    ADD COLUMN IF NOT EXISTS id_item INT,
    ADD COLUMN IF NOT EXISTS id_prato_novo INT,
    ADD COLUMN IF NOT EXISTS nome_comanda_nova VARCHAR(100);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_solicitacao_edicao_item') THEN
        ALTER TABLE solicitacao_edicao
            ADD CONSTRAINT fk_solicitacao_edicao_item
            FOREIGN KEY (id_item) REFERENCES item_pedido(id_item) ON DELETE SET NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_solicitacao_edicao_prato_novo') THEN
        ALTER TABLE solicitacao_edicao
            ADD CONSTRAINT fk_solicitacao_edicao_prato_novo
            FOREIGN KEY (id_prato_novo) REFERENCES prato(id_prato) ON DELETE SET NULL;
    END IF;
END $$;
