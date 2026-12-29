-- Consultas da tela Saúde do banco, do modo dono.

-- titulo: Falhas por site e motor
SELECT
  site.nome AS Site,
  ferramenta.versao AS Motor,
  COUNT(download.erro) AS Falhas,
  COUNT(*) AS Total
FROM download
JOIN site ON site.id = download.site_id
JOIN ferramenta ON ferramenta.id = download.ferramenta_id
GROUP BY site.nome, ferramenta.versao
HAVING COUNT(download.erro) > 0
ORDER BY Falhas DESC, Motor DESC
LIMIT 10;

-- titulo: Erros mais comuns
SELECT substr(erro, 1, 90) AS Erro, COUNT(*) AS Vezes
FROM download
WHERE erro IS NOT NULL
GROUP BY substr(erro, 1, 90)
ORDER BY Vezes DESC
LIMIT 5;

-- titulo: Linhas por tabela
SELECT 'download' AS Tabela, COUNT(*) AS Linhas FROM download
UNION ALL SELECT 'arquivo', COUNT(*) FROM arquivo
UNION ALL SELECT 'site', COUNT(*) FROM site
UNION ALL SELECT 'ferramenta', COUNT(*) FROM ferramenta
UNION ALL SELECT 'tag', COUNT(*) FROM tag
UNION ALL SELECT 'arquivo_tag', COUNT(*) FROM arquivo_tag
UNION ALL SELECT 'categoria', COUNT(*) FROM categoria
UNION ALL SELECT 'compressao', COUNT(*) FROM compressao
UNION ALL SELECT 'conquista', COUNT(*) FROM conquista;
