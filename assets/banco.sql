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
  uri          TEXT
);

CREATE TABLE tag (
  id   INTEGER PRIMARY KEY,
  nome TEXT NOT NULL UNIQUE
);

CREATE TABLE arquivo_tag (
  arquivo_id INTEGER NOT NULL REFERENCES arquivo(id),
  tag_id     INTEGER NOT NULL REFERENCES tag(id),
  PRIMARY KEY (arquivo_id, tag_id)
);
