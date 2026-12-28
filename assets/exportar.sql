-- Arquivos CSV do modo dono. No Power BI, ligue arquivos.download_id com downloads.download_id.

-- titulo: downloads
SELECT
  download.id AS download_id,
  download.data_hora,
  site.nome AS site,
  download.qualidade,
  download.status,
  download.duracao_seg,
  ferramenta.versao AS versao_ytdlp,
  download.link,
  download.erro
FROM download
JOIN site ON site.id = download.site_id
JOIN ferramenta ON ferramenta.id = download.ferramenta_id
ORDER BY download.id;

-- titulo: arquivos
SELECT
  arquivo.id AS arquivo_id,
  arquivo.download_id,
  arquivo.origem_id,
  arquivo.data_hora,
  arquivo.nome,
  arquivo.tipo_arquivo,
  arquivo.tamanho_mb,
  arquivo.oculto,
  categoria.nome AS categoria,
  compressao.nivel AS compressao,
  compressao.mb_antes,
  (SELECT group_concat(tag.nome, ', ') FROM arquivo_tag JOIN tag ON tag.id = arquivo_tag.tag_id
   WHERE arquivo_tag.arquivo_id = arquivo.id) AS tags
FROM arquivo
LEFT JOIN categoria ON categoria.id = arquivo.categoria_id
LEFT JOIN compressao ON compressao.arquivo_id = arquivo.id
ORDER BY arquivo.id;
