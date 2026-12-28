-- titulo: Taxa de falha por site
SELECT
  site.nome,
  COUNT(*) AS total,
  COUNT(download.erro) AS falhas,
  ROUND(100.0 * COUNT(download.erro) / COUNT(*), 1) AS pct_falha
FROM download
JOIN site ON site.id = download.site_id
GROUP BY site.nome
ORDER BY pct_falha DESC;

-- titulo: Espaço por tipo de arquivo
SELECT tipo_arquivo, SUM(tamanho_mb) AS total_mb
FROM arquivo
GROUP BY tipo_arquivo;

-- titulo: Downloads por qualidade
SELECT qualidade, COUNT(*) AS total_downloads
FROM download
GROUP BY qualidade;

-- titulo: Tempo médio por site (segundos)
SELECT site.nome, AVG(download.duracao_seg) AS tempo_medio
FROM download
JOIN site ON site.id = download.site_id
GROUP BY site.nome;

-- titulo: MB baixados por site
SELECT site.nome, SUM(arquivo.tamanho_mb) AS total_mb
FROM arquivo
JOIN download ON download.id = arquivo.download_id
JOIN site ON site.id = download.site_id
GROUP BY site.nome;
