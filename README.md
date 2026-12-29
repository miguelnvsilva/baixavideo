# BaixaVideo

**Cole, baixe, transforme.**

App Android que baixa vídeo, áudio e imagem por link, corta, comprime, converte em MP3 e melhora imagens. O histórico fica num banco SQLite, com tags, categorias e estatísticas em SQL.

<p>
  <img src="docs/inicio-claro.png" width="260" alt="Tela inicial no tema claro">
  <img src="docs/inicio-escuro.png" width="260" alt="Tela inicial no tema escuro">
</p>

**Autoria:** modelagem do banco e consultas SQL feitas por mim, com orientação de IA durante o estudo. App Android desenvolvido com IA.

## O que ele faz

- Baixa vídeos por link, também pelo menu Compartilhar
- Aceita vários links de uma vez e avisa quando um vídeo já foi baixado
- Baixa só o áudio, em MP3, até de link de som do TikTok
- Baixa imagens por link, na maior qualidade que o site mostrar
- Leva as figurinhas do mascote para o WhatsApp
- Converte em MP3 vídeos e áudios do celular, inclusive os do WhatsApp
- Corta um trecho de vídeo ou áudio, vendo antes
- Comprime vídeos em três níveis e mostra o tamanho antes e depois
- Aumenta e melhora imagens no próprio celular, sem enviar a ninguém
- Guarda histórico com busca, tags e categorias
- Mostra duração e resolução, renomeia e edita título, artista e álbum
- Mostra estatísticas em gráficos, calculadas em SQL
- Faz backup do banco e restaura depois
- Tem ícones que a pessoa libera usando o app, com raridade e metas
- Tema claro ou escuro
- Copia um diagnóstico quando algo falha, para facilitar o conserto
- Recebe sugestões por um formulário, sem pedir e-mail
- Atualiza sozinho no Wi-Fi, buscando nas [Releases](https://github.com/miguelnvsilva/baixavideo/releases)

## Play, o mascote

![Os seis humores do Play](docs/play.png)

Ele dorme quando não tem nada para baixar, corre durante um download e reage a acertos, erros, links repetidos e conquistas. Imagens geradas com IA.

## Ícones e conquistas

![Os nove ícones, de Comum a Lendário](docs/icones.png)

Cada conquista é uma consulta SQL: [`assets/conquistas.sql`](assets/conquistas.sql). O que já foi ganho fica na tabela `conquista`, então apagar o histórico não tira o ícone de ninguém. Imagens geradas com IA.

## Banco de dados

```mermaid
erDiagram
  site ||--o{ download : "tem"
  ferramenta ||--o{ download : "faz"
  download ||--o{ arquivo : "gera"
  arquivo ||--o{ arquivo : "origem da conversão"
  arquivo ||--o{ arquivo_tag : ""
  tag ||--o{ arquivo_tag : ""
  arquivo ||--o{ compressao : "economia"
  categoria ||--o{ arquivo : "organiza"
```

- `download` guarda cada tentativa, com sucesso ou falha, para medir a taxa de falha.
- `arquivo` só existe quando algo foi salvo no celular.
- `arquivo_tag` liga vários arquivos a várias tags.
- `conquista` guarda a meta de cada ícone e quando ele foi ganho. `ganhou_em` vazio quer dizer que ainda não foi.
- `arquivo.oculto` tira o item da lista sem apagar o dado (soft delete), para as estatísticas continuarem.
- `categoria` é uma por arquivo, diferente das tags, que podem ser várias.
- `compressao` guarda o tamanho antes e depois, para somar o espaço economizado.
- `ferramenta` guarda a versão do yt-dlp, para saber se as falhas começaram depois de uma atualização.

Tabelas: [`assets/banco.sql`](assets/banco.sql)

## Perguntas respondidas com SQL

1. Qual site falha mais?
2. Quanto espaço cada tipo de arquivo ocupa?
3. Qual qualidade é mais baixada?
4. Quanto tempo leva, em média, um download de cada site?
5. Quantos MB vieram de cada site?
6. Quantos downloads por dia nos últimos 14 dias?
7. Quanto espaço a compressão economizou?

As consultas 6 e 7 foram escritas com IA.

Consultas: [`assets/consultas.sql`](assets/consultas.sql). O app roda essas mesmas consultas na tela Estatísticas.

## Tecnologias

SQLite, SQL, Java (Android), [yt-dlp](https://github.com/yt-dlp/yt-dlp), [gallery-dl](https://github.com/mikf/gallery-dl) (GPL-2.0, executado à parte), ffmpeg, [ncnn](https://github.com/Tencent/ncnn) com os modelos do [Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN) (BSD-3) e do [U-2-Net](https://github.com/xuebinqin/U-2-Net) (Apache-2.0), figurinhas do [KLIPY](https://klipy.com) e [youtubedl-android](https://github.com/yausername/youtubedl-android).

Publicação automática com [GitHub Actions](.github/workflows/release.yml): a cada versão nova, o workflow monta o APK, confere a assinatura e cria a Release.

Como compilar: [`COMPILAR.txt`](COMPILAR.txt). Licença: GPL-3.0.
