CREATE TABLE pix_tentativa (
    id VARCHAR(36) NOT NULL,
    chave_hash VARCHAR(64) NOT NULL,
    valor DECIMAL(18, 2) NOT NULL,
    risco VARCHAR(10) NOT NULL,
    pontuacao INTEGER NOT NULL,
    decisao VARCHAR(40) NOT NULL,
    sinais_json TEXT NOT NULL,
    criada_em DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_pix_tentativa_criada_em ON pix_tentativa (criada_em);
CREATE INDEX idx_pix_tentativa_risco ON pix_tentativa (risco);
