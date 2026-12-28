-- titulo: Downloads por dia
WITH RECURSIVE dia (d) AS (
  SELECT date('now', 'localtime', '-13 days')
  UNION ALL
  SELECT date(d, '+1 day') FROM dia WHERE d < date('now', 'localtime')
)
SELECT strftime('%d/%m', d) AS Dia, COUNT(download.id) AS Downloads
FROM dia
LEFT JOIN download ON date(download.data_hora) = d AND download.status = 'ok'
GROUP BY d
ORDER BY d;

-- titulo: Taxa de falha por site
SELECT
  site.nome AS Site,
  COUNT(*) AS Total,
  COUNT(download.erro) AS Falhas,
  ROUND(100.0 * COUNT(download.erro) / COUNT(*), 1) AS "% de falha"
FROM download
JOIN site ON site.id = download.site_id
GROUP BY site.nome
ORDER BY "% de falha" DESC;

-- titulo: Espaço por tipo de arquivo
SELECT tipo_arquivo AS Tipo, SUM(tamanho_mb) AS MB
FROM arquivo
GROUP BY tipo_arquivo;

-- titulo: Downloads por qualidade
SELECT qualidade AS Qualidade, COUNT(*) AS Downloads
FROM download
GROUP BY qualidade;

-- titulo: Tempo médio por site
SELECT site.nome AS Site, AVG(download.duracao_seg) AS Segundos
FROM download
JOIN site ON site.id = download.site_id
GROUP BY site.nome;

-- titulo: MB baixados por site
SELECT site.nome AS Site, SUM(arquivo.tamanho_mb) AS MB
FROM arquivo
JOIN download ON download.id = arquivo.download_id
JOIN site ON site.id = download.site_id
WHERE arquivo.origem_id IS NULL -- MP3, corte e compressão não vieram do site
GROUP BY site.nome;

-- titulo: Espaço economizado
SELECT nivel AS "Compressão", COUNT(*) AS "Vídeos", SUM(mb_antes - mb_depois) AS "MB economizados"
FROM compressao
GROUP BY nivel;
