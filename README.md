# JARVIS para Android

Assistente por voz nativo (Kotlin + Jetpack Compose), Android 8.0 ou superior.

## 1. Compilar usando só o celular (GitHub Actions)

1. No navegador, entre em github.com e crie um repositório **privado** (por exemplo `jarvis`), marcando "Add a README".
2. **Add file > Upload files**: envie `jarvis-android.zip` sem extrair. Toque em **Commit changes**.
3. **Add file > Create new file**: no nome, digite `.github/workflows/build.yml`. Cole o conteúdo do arquivo `build.yml` que acompanha o zip. **Commit changes**.
4. Abra a aba **Actions**, entre em "Compilar JARVIS" e espere o sinal verde (alguns minutos).
5. Na execução concluída, baixe **jarvis-apk** em *Artifacts*. É um zip: extraia e toque no `app-debug.apk`.
6. Autorize "instalar apps desconhecidos" para o navegador ou gerenciador de arquivos.

Se aparecer um X vermelho, abra o passo "Compilar", copie as linhas com `e:` ou `error` e envie para correção.

Para atualizar: envie o novo zip por cima do antigo. A compilação roda sozinha e o APK novo instala sobre o anterior.

Alternativa no computador: abra a pasta no Android Studio e use Run.

## 2. Configurar a API de IA (Gemini)

1. Abra https://aistudio.google.com, entre com a conta Google e toque em **Get API key** (Criar chave de API).
2. No JARVIS, toque e segure a esfera, cole a chave (começa com `AIza`) e toque em **Salvar**.

Modelo padrão: `gemini-3.5-flash-lite`, o mais econômico, pensado para a chave gratuita. Para respostas mais inteligentes,
troque no mesmo painel por `gemini-3.8-flash`, sabendo que a cota grátis acaba mais rápido.
Os nomes mudam com o tempo; se aparecer "modelo não encontrado", confira a lista em ai.google.dev/gemini-api/docs/models.
**Chave gratuita:** há limite de pedidos por minuto e por dia. Cada comando que usa a IA gasta um ou mais pedidos.
Comandos simples (lanterna, volume, bateria, hora, abrir app) não gastam nada. A voz natural vem **desligada** para poupar
a cota; ligue nos ajustes se quiser. Busca na web e análise de foto podem não estar liberadas no plano gratuito.
A chave fica cifrada no Android Keystore. Nunca a coloque no código nem no GitHub.
No plano gratuito do Google, os textos enviados podem ser usados para melhorar os produtos deles; confira os termos antes de usar com dados pessoais.

Sem chave funcionam apenas os comandos locais: abrir app, lanterna, volume, configurações, trocar voz e painel.

## 2b. Voz natural e escuta offline

Nos ajustes (toque e segure a bola), seção **Voz e escuta**:

- **Voz natural (Gemini):** usa o modelo `gemini-3.8-flash-tts` com voz masculina (Charon). Gasta a cota da sua chave e
  acrescenta cerca de um a dois segundos antes de falar. Se falhar, o Android fala no lugar. "Trocar voz" muda entre
  Charon, Orus, Fenrir, Algenib, Alnilam, Achird e Puck.
- **"Ei, Jarvis" offline:** baixa uma vez o modelo de voz português do Vosk (cerca de 30 MB, de alphacephei.com) e passa
  a ouvir "Ei, Jarvis", "Pare" e "Confirmar" sem internet. O reconhecimento do Google só entra para ouvir o comando.
  Vem desligado por padrão. Se algo falhar, desligue a opção.

## 3. Permissões (painel de ajustes)

| Permissão | Para quê |
|---|---|
| Microfone | Ouvir |
| Contatos, telefone | Ligar, atender, achar contatos |
| Notificações | Ler e responder mensagens novas |
| Acessibilidade | Ler a tela, tocar, digitar, rolar, tocar em enviar no WhatsApp |
| Sobrepor a outros apps | Abrir apps quando o JARVIS está em segundo plano |

**Android 13+:** se notificações ou acessibilidade aparecerem bloqueadas ("configuração restrita"),
abra *Detalhes do app*, menu de três pontos, **Permitir configurações restritas**.

O Play Protect pode alertar por ser um app instalado fora da loja com permissões fortes.

Instale também: app **Google** (reconhecimento de voz) e **Serviços de fala do Google** com a voz Português (Brasil).

## 4. Como usar

- "Ei, Jarvis, ligue a lanterna"
- "Ei, Jarvis, pesquise receitas de cuscuz no YouTube"
- "Ei, Jarvis, mande uma mensagem para Ana dizendo que chego às oito" → "confirmar"
- "Ei, Jarvis, quais são minhas mensagens novas?" → "responda que já vou"
- "Ei, Jarvis, ligue para João"
- "Ei, Jarvis, me lembre de pagar a conta amanhã às nove"
- "Ei, Jarvis, quando eu disser trabalho, é o contato Carlos Chefe"
- "Pare" interrompe a fala. Tocar na esfera também.
- Depois de uma resposta há cerca de 10 segundos para continuar sem repetir "Ei, Jarvis".

Voz: o Android não informa se uma voz é masculina. Diga "trocar voz" até achar a preferida.

## 4b. O que mais ele faz

- **Web:** "pesquise o placar do jogo de hoje", "leia esta página: https://..." (só páginas públicas; endereços da rede local são bloqueados).
- **Celular:** bateria, Wi-Fi, hora e data, sem usar a IA.
- **Agenda:** "o que tenho amanhã?" e "marca dentista sexta às 15h" (abre a agenda preenchida; você toca em salvar).
- **Música:** "pausa", "próxima", "toca Djavan". O controle exige o acesso a notificações ativado.
- **Resumo do dia:** "bom dia, Jarvis". Guarde sua cidade: "lembre que minha cidade é Fortaleza".
- **Obsidian:** escolha a pasta do cofre nos ajustes. "Anota que preciso trocar o filtro", "cria uma nota chamada Ideias", "o que anotei sobre o app?". Só acrescenta ou cria, nunca sobrescreve.
- **Câmera:** "o que está escrito nisto?" tira uma foto e o Gemini responde. O app precisa estar aberto na tela.
- **Listas e gastos:** "adiciona leite na lista de compras", "gastei 30 no mercado", "quanto gastei esta semana?".
- **Rotinas:** "lembre: rotina dormir é silenciar, criar alarme às 6 e apagar a lanterna". Depois, "rotina dormir".
- **Segurança:** ligar, enviar, responder, tocar e digitar sempre pedem "confirmar" por voz.
- **Histórico:** "abrir histórico" mostra o que ele executou.
- **Modo conversa:** fica ouvindo por 2 minutos depois de cada resposta; diga "obrigado" para encerrar.
- **Atualização:** "verificar atualização" compara com a última compilação do GitHub.
- **Ajustes por voz:** "personalidade formal / descontraída / curta".

## 5. Limites reais

- **Segundo plano:** a escuta usa o SpeechRecognizer num serviço em primeiro plano. Alguns fabricantes
  bloqueiam o microfone ou encerram o serviço com a tela apagada. O uso garantido é com o JARVIS aberto.
- **Bateria e bipes:** o SpeechRecognizer não foi feito para escuta contínua. Consome bateria e alguns
  aparelhos emitem um bipe a cada reinício. Um motor de palavra de ativação dedicado resolveria isso.
- **"Pare":** com volume alto, o microfone pode não ouvir por cima da própria voz.
- **WhatsApp:** só lê mensagens que ainda estão nas notificações, não o histórico. Para mensagem nova,
  abre a conversa pronta; o toque automático em enviar exige acessibilidade e pode parar de funcionar
  se o WhatsApp mudar a tela. Automatizar o WhatsApp pode contrariar os termos dele.
- **Chamadas:** atende apenas ligações telefônicas comuns (não do WhatsApp), com uma função do Android
  marcada como obsoleta. Com o telefone tocando, o reconhecimento pode não ouvir o comando.
- **Tela bloqueada:** o JARVIS não desbloqueia o aparelho.
- **Navegação em apps:** depende de o app expor textos à acessibilidade; jogos e alguns bancos não expõem.

## 6. Privacidade e segurança

- Comandos, memória e, quando você pede, notificações e textos da tela são enviados à API de IA.
- O reconhecimento de voz é feito pelo serviço do aparelho, que pode enviar áudio ao fornecedor.
- Ligar, enviar, responder, tocar e digitar sempre exigem confirmação, verificada pelo código.
- Depois de ler notificações ou telas, abrir links, pesquisar e gravar memória também pedem confirmação.

## 7. Estrutura

    core/      controlador, estados, palavra de ativação, comandos locais
    ai/        cliente da API, laço de agente, ferramentas
    voice/     reconhecimento e fala
    actions/   apps, aparelho, telefone, lembretes
    services/  microfone, notificações, acessibilidade, receptores
    ui/        esfera e painéis (Compose)
    data/      preferências e memória

Para trocar de IA, substitua `ai/GeminiClient.kt` e `ai/Agent.kt`.
