CREATE TABLE denuncia (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chave_hash VARCHAR(64) NOT NULL,
    descricao VARCHAR(500),
    ja_fez_pix BOOLEAN NOT NULL,
    criada_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_denuncia_chave ON denuncia (chave_hash);
