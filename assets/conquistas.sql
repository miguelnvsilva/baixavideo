-- Quanto a pessoa ja fez para cada conquista. O titulo e o nome na tabela conquista.

-- titulo: Cachorrinho
SELECT COUNT(*) FROM download WHERE status = 'ok';

-- titulo: Gatinho
SELECT COUNT(*) FROM download WHERE status = 'ok';

-- titulo: Neon
SELECT COUNT(*) FROM arquivo WHERE tipo_arquivo = 'audio';

-- titulo: Retrô
SELECT COUNT(DISTINCT site_id) FROM download WHERE status = 'ok';

-- titulo: Hacker
SELECT COUNT(*) FROM download WHERE status = 'ok';

-- titulo: Fogo
SELECT COUNT(*) FROM download WHERE status = 'falhou';

-- titulo: Imperial
SELECT COUNT(*) FROM download WHERE status = 'ok';
