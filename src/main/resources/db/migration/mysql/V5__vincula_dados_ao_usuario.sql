-- Alertas (denuncias) sao dados da comunidade: se o autor sai, o alerta fica sem dono.
ALTER TABLE denuncia ADD COLUMN criada_por BIGINT NULL;
CREATE INDEX idx_denuncia_criada_por ON denuncia (criada_por);
ALTER TABLE denuncia ADD CONSTRAINT fk_denuncia_usuario
    FOREIGN KEY (criada_por) REFERENCES usuario (id) ON DELETE SET NULL;

-- Transacoes simuladas sao dados pessoais: se o usuario sai, elas saem junto.
ALTER TABLE pix_tentativa ADD COLUMN usuario_id BIGINT NULL;
ALTER TABLE pix_tentativa ADD COLUMN observacao VARCHAR(300) NULL;
CREATE INDEX idx_pix_tentativa_usuario ON pix_tentativa (usuario_id);
ALTER TABLE pix_tentativa ADD CONSTRAINT fk_pix_tentativa_usuario
    FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE;
