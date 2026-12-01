INSERT INTO analista (nome, email) VALUES
  ('Ana Souza', 'ana.souza@sentinel.com'),
  ('Bruno Lima', 'bruno.lima@sentinel.com'),
  ('Carla Mendes', 'carla.mendes@sentinel.com');

INSERT INTO incidente (titulo, descricao, categoria, severidade, status, origem, detalhes_resolucao, analista_id, data_registro, data_atualizacao) VALUES
  ('Login fora do horário', 'Tentativas de acesso ao ERP às 3h da manhã com credenciais válidas.', 'ACESSO_NAO_AUTORIZADO', 'ALTA', 'EM_ANALISE', 'SIEM', NULL, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('Ransomware em estação', 'Arquivos criptografados detectados na estação do setor financeiro.', 'MALWARE', 'CRITICA', 'ABERTO', 'Antivírus', NULL, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('Site institucional fora do ar', 'Indisponibilidade do site por 40 minutos.', 'INDISPONIBILIDADE', 'MEDIA', 'RESOLVIDO', 'Monitoramento', 'Servidor reiniciado e certificado renovado.', 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);