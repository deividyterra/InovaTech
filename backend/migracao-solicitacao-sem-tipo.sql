-- Separa solicitações de exclusão e compartilha a sequência de IDs das solicitações.

CREATE TABLE IF NOT EXISTS solicitacao_exclusao (
    id_solicitacao INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_pedido INT NOT NULL,
    id_garcom INT NOT NULL,
    id_gestor INT,
    descricao VARCHAR(500) NOT NULL,
    status VARCHAR(10) NOT NULL DEFAULT 'PENDENTE'
        CHECK (status IN ('PENDENTE', 'ACEITA', 'RECUSADA')),
    criada_em TIMESTAMP NOT NULL DEFAULT NOW(),
    respondida_em TIMESTAMP,
    CONSTRAINT fk_solicitacao_exclusao_pedido
        FOREIGN KEY (id_pedido) REFERENCES pedido(id_pedido) ON DELETE CASCADE,
    CONSTRAINT fk_solicitacao_exclusao_garcom
        FOREIGN KEY (id_garcom) REFERENCES usuario(id_usuario),
    CONSTRAINT fk_solicitacao_exclusao_gestor
        FOREIGN KEY (id_gestor) REFERENCES usuario(id_usuario),
    CONSTRAINT chk_solicitacao_exclusao_resposta
        CHECK (
            (status = 'PENDENTE' AND respondida_em IS NULL)
            OR (status <> 'PENDENTE' AND respondida_em IS NOT NULL)
        )
);

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'solicitacao_edicao' AND column_name = 'tipo'
    ) THEN
        INSERT INTO solicitacao_exclusao
            (id_solicitacao, id_pedido, id_garcom, id_gestor, descricao, status, criada_em, respondida_em)
        OVERRIDING SYSTEM VALUE
        SELECT id_solicitacao, id_pedido, id_garcom, id_gestor, descricao, status, criada_em, respondida_em
        FROM solicitacao_edicao
        WHERE tipo = 'EXCLUSAO'
        ON CONFLICT (id_solicitacao) DO NOTHING;

        DELETE FROM solicitacao_edicao WHERE tipo = 'EXCLUSAO';
        ALTER TABLE solicitacao_edicao DROP COLUMN tipo;
    END IF;
END $$;

CREATE SEQUENCE IF NOT EXISTS solicitacao_id_seq;
ALTER TABLE solicitacao_edicao ALTER COLUMN id_solicitacao DROP IDENTITY IF EXISTS;
ALTER TABLE solicitacao_exclusao ALTER COLUMN id_solicitacao DROP IDENTITY IF EXISTS;
ALTER TABLE solicitacao_edicao ALTER COLUMN id_solicitacao SET DEFAULT nextval('solicitacao_id_seq');
ALTER TABLE solicitacao_exclusao ALTER COLUMN id_solicitacao SET DEFAULT nextval('solicitacao_id_seq');

SELECT setval(
    'solicitacao_id_seq',
    COALESCE((SELECT MAX(id_solicitacao) FROM (
        SELECT id_solicitacao FROM solicitacao_edicao
        UNION ALL
        SELECT id_solicitacao FROM solicitacao_exclusao
    ) ids), 0) + 1,
    false
);