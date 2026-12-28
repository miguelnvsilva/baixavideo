-- Banco do BaixaVideo (SQLite)

CREATE TABLE site (
  id   INTEGER PRIMARY KEY,
  nome TEXT NOT NULL UNIQUE
);

CREATE TABLE ferramenta (
  id     INTEGER PRIMARY KEY,
  nome   TEXT NOT NULL,
  versao TEXT NOT NULL,
  UNIQUE (nome, versao)
);

CREATE TABLE download (
  id            INTEGER PRIMARY KEY,
  site_id       INTEGER NOT NULL REFERENCES site(id),
  ferramenta_id INTEGER NOT NULL REFERENCES ferramenta(id),
  link          TEXT NOT NULL,
  data_hora     TEXT NOT NULL,
  qualidade     TEXT NOT NULL,
  status        TEXT NOT NULL CHECK (status IN ('ok', 'falhou')),
  duracao_seg   INTEGER NOT NULL,
  erro          TEXT
);

-- download_id fica vazio quando o arquivo nao veio de um link (video da galeria convertido em MP3)
CREATE TABLE arquivo (
  id           INTEGER PRIMARY KEY,
  download_id  INTEGER REFERENCES download(id),
  nome         TEXT NOT NULL,
  tipo_arquivo TEXT NOT NULL,
  tamanho_mb   REAL NOT NULL,
  origem_id    INTEGER REFERENCES arquivo(id),
  data_hora    TEXT NOT NULL,
  uri          TEXT,
  categoria_id INTEGER REFERENCES categoria(id),
  oculto       INTEGER NOT NULL DEFAULT 0 -- 1: saiu da lista, mas continua nas estatisticas
);

-- uma por arquivo, diferente das tags, que podem ser varias
CREATE TABLE categoria (
  id   INTEGER PRIMARY KEY,
  nome TEXT NOT NULL UNIQUE
);

INSERT INTO categoria (nome) VALUES ('Engraçado'), ('Estudo'), ('Jogos'), ('Música');

CREATE TABLE tag (
  id   INTEGER PRIMARY KEY,
  nome TEXT NOT NULL UNIQUE
);

CREATE TABLE arquivo_tag (
  arquivo_id INTEGER NOT NULL REFERENCES arquivo(id),
  tag_id     INTEGER NOT NULL REFERENCES tag(id),
  PRIMARY KEY (arquivo_id, tag_id)
);

-- arquivo_id fica vazio se a pessoa tirar o video do historico, para a economia continuar contando
CREATE TABLE compressao (
  id         INTEGER PRIMARY KEY,
  arquivo_id INTEGER REFERENCES arquivo(id),
  nivel      TEXT NOT NULL CHECK (nivel IN ('leve', 'media', 'forte')),
  mb_antes   REAL NOT NULL,
  mb_depois  REAL NOT NULL,
  data_hora  TEXT NOT NULL
);

-- ganhou_em fica vazio ate a pessoa ganhar. Os de meta 0 ja vem liberados.
CREATE TABLE conquista (
  id        INTEGER PRIMARY KEY,
  nome      TEXT NOT NULL UNIQUE,
  raridade  TEXT NOT NULL CHECK (raridade IN ('Comum', 'Raro', 'Épico', 'Lendário')),
  meta      INTEGER NOT NULL,
  unidade   TEXT NOT NULL,
  ganhou_em TEXT
);

INSERT INTO conquista (nome, raridade, meta, unidade, ganhou_em) VALUES
  ('Padrão',      'Comum',    0,   'downloads',        datetime('now', 'localtime')),
  ('Minimalista', 'Comum',    0,   'downloads',        datetime('now', 'localtime')),
  ('Cachorrinho', 'Comum',    1,   'download',         NULL),
  ('Gatinho',     'Raro',     5,   'downloads',        NULL),
  ('Neon',        'Raro',     5,   'áudios em MP3',    NULL),
  ('Retrô',       'Épico',    4,   'sites diferentes', NULL),
  ('Hacker',      'Épico',    30,  'downloads',        NULL),
  ('Fogo',        'Épico',    10,  'falhas',           NULL),
  ('Imperial',    'Lendário', 100, 'downloads',        NULL);
