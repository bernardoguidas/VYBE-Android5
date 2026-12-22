# VYBE Player para Android

Versão Android do VYBE Player: **toca músicas, organiza playlists e baixa do YouTube direto no celular**.

- Interface: Kotlin + Jetpack Compose (abas Player, Baixar e Config)
- Áudio: Media3 / ExoPlayer, com notificação e tocando em segundo plano
- Downloads: yt-dlp + ffmpeg embutidos (biblioteca youtubedl-android), em serviço de primeiro plano
- As subpastas de `Music/VYBE` viram playlists, como no programa do computador

## Como gerar o APK (sem instalar nada no computador)

1. Crie uma conta e um repositório novo no GitHub (pode ser privado).
2. Envie **todos** os arquivos desta pasta, incluindo a pasta oculta `.github`.
   Se o envio por arrastar não levar a `.github`, use *Add file > Create new file*, digite
   `.github/workflows/build.yml` e cole o conteúdo do arquivo que está nesse caminho.
3. Abra a aba **Actions** do repositório. O build roda sozinho a cada envio (ou clique em *Run workflow*).
4. Quando terminar (uns 5 a 10 minutos), abra a execução e baixe o arquivo **VYBE-Player-APK** em *Artifacts*.
   Descompacte o zip: dentro está o `.apk`.
5. Passe o `.apk` para o celular e instale. O Android vai pedir para permitir instalar de "fontes desconhecidas".

Se o build falhar, abra a execução em Actions, copie o erro vermelho e me envie.

## Onde ficam os arquivos

Tudo vai para **Downloads/VYBE MUSICS**: as músicas em `MP3` e os vídeos em `MP4`; cada playlist vira uma subpasta.
Para isso o app pede "Acesso a todos os arquivos" (Android 11+) na primeira abertura, ou em Config > Armazenamento.
Sem a permissão ele usa a pasta interna do app e, ao liberar depois, move tudo para Downloads/VYBE MUSICS.

## Novo visual (5 abas)

- **Início:** logo VYBE, busca ("Pesquisar ou colar link"), categorias (Tudo, Música, Jogos, Mixes, Lo-fi, Rock, Funk) e um
  feed de vídeos. Cada cartão tem o ícone de baixar (usa o formato escolhido) e o menu ⋮ (MP3, MP4 ou detalhes e qualidade).
  "Tudo" usa o que você mais ouve; sem histórico, mostra músicas em alta.
- **Música:** busca de música, "Ouvir de novo", "Suas favoritas", "Parecidas com o que você ouve" (Discover) e "Músicas em alta".
- **Vídeos:** biblioteca de vídeos (MP4) com ordem, legendas e janela flutuante.
- **Arquivos:** tudo o que foi baixado (música e vídeo) com filtro Todos/Vídeo/Música, busca, seleção para apagar vários,
  contador da fila de downloads e o cartão "Playlists" (abre a biblioteca com ordenar, renomear e apagar).
- **Eu:** histórico, playlists, favoritas e atalhos (configurações, acompanhar playlist, compartilhar).
- A busca/prévia de download, a biblioteca de playlists e as configurações abrem em páginas com botão de voltar.

## Novidades desta versão

- **Compartilhar:** no YouTube, toque em Compartilhar e escolha o VYBE; o link abre na aba Baixar já buscando.
- **Link copiado:** ao abrir o app com um link do YouTube copiado, ele pergunta se quer buscar (desligue em Config > Links).
- **Legendas:** na aba Baixar, ligue "Baixar legendas"; os arquivos .srt aparecem no botão CC do player de vídeos.
- **Favoritas:** coração na tela cheia e no menu ⋮ da música; a playlist automática "Favoritas" fica nos chips do Player.
- **Fila:** botão de fila na tela cheia do player: pular, subir, descer e tirar músicas.
- **Fila de downloads:** na aba Baixar, o botão vira "Adicionar à fila" enquanto algo está baixando; a fila mostra
  o que baixa agora e o que vem depois (dá para tirar itens ou limpar). O cancelar pula para o próximo.
- **Temas prontos:** Escuro, Neon, Claro, Oceano e Pôr do sol em Config > Aparência; depois dá para ajustar cada cor.
- **Picture-in-picture:** no player de vídeos, o botão "Janela" (ou sair do app com o vídeo tocando) abre o vídeo
  numa janela flutuante. Precisa do Android 8 ou mais novo.
- **Visualizador de áudio:** na tela cheia do player (barras, ondas ou círculo que pulsa com a batida). Toque nele
  para trocar o estilo; a escolha também fica em Config.
- **Widget:** na tela inicial, segure em um espaço vazio > Widgets > VYBE Player. Mostra a música e tem anterior,
  tocar/pausar e próxima. Os botões funcionam com o VYBE tocando (ou foi o último a tocar).
- **VYBE Discover:** aba nova que olha as músicas que você mais ouve e sugere outras parecidas (usa o "mix" do
  YouTube de cada uma e tira o que você já tem). Cada sugestão tem Baixar (entra na fila) e Ver. O app só passa a
  saber o que você ouve a partir desta versão.
- **Animações:** troca suave (fade) da capa, do título e do papel de parede ao mudar de música.

## Usando

- **Player:** músicas por playlist (chips no topo). ⋮ ao lado de cada música: tocar em seguida, adicionar à fila,
  mover para cima/baixo e apagar. ⋮ da playlist: ordenar, inverter, renomear e apagar. Toque no player de baixo
  para abrir a tela cheia, onde também está o **volume de 0 a 200%** (acima de 100% amplifica além do celular).
- **Vídeos:** os MP4 baixados ficam nesta aba, separados da música. Cada vídeo tem ⋮ com mover para cima/baixo,
  e apagar; a playlist tem ordenação, inverter e apagar. Toque para assistir.
- **Baixar:** digite o nome ou cole um link e toque na lupa. O app mostra **capa, nome e músicas** para conferir.
  Escolha **MP3** (48 a 320 kbps) ou **MP4** (144p a 1080p ou Máximo). Em playlists há o botão
  "Acompanhar esta playlist" para baixar sempre as novidades.
- **Config:**
  - *Papel de parede:* capa da música, **fotos** ou **vídeos** (ao marcar abre a galeria/Google Fotos) ou
    **sem fundo** (padrão ou uma cor escolhida na paleta, por nome, #HEX ou R,G,B).
  - *Cores* (toque na engrenagem ⚙ ao lado de cada item para abrir a paleta): textos verdes, textos pretos, textos do cmd (área de instalação) e **opacidade do fundo** dos painéis
    (0% deixa só as letras sobre o papel de parede).
  - *Reprodução:* voltar na mesma música e no mesmo momento, e volume até 200%.
  - *Playlists que se atualizam sozinhas:* cole links; o app confere ao abrir e a cada 6 horas (só no Wi-Fi, se
    marcado) e baixa só o que é novo. Na primeira vez baixa a playlist toda.
  - Formatos de áudio, cookies.txt e atualização do yt-dlp.

## Se o YouTube bloquear

O erro "Sign in to confirm you're not a bot" também pode aparecer no celular. Exporte um `cookies.txt` do YouTube
no navegador do computador e importe em Config > Importar cookies.txt. Se os downloads pararem de funcionar de uma
hora para outra, use Config > Atualizar yt-dlp.

## Limitações desta primeira versão

- Não foi compilado nem testado no aparelho antes da entrega: podem aparecer erros de build ou ajustes de interface.
- Sem Spotify (só YouTube). A sincronização automática em segundo plano depende do Android deixar o app rodar (economia de bateria pode atrasar).
- Só toca músicas baixadas pelo próprio app.
- O APK gerado é de depuração (assinado com a chave de debug), próprio para uso pessoal e para o curso.
- A biblioteca youtubedl-android é GPL-3.0, então este app também deve seguir a GPL-3.0 se for distribuído.
- Lojas como a Google Play proíbem apps que baixam do YouTube: instale o APK direto no celular.
