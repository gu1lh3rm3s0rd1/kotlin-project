# Constância: app de acompanhamento de hábitos

## Descrição

O **Constância** ajuda a acompanhar hábitos do dia a dia, como beber água, ler ou meditar.
O usuário cadastra cada hábito com uma meta semanal (de 1 a 7 vezes por semana), vê a lista
de hábitos e marca quais já fez hoje. Os dados ficam salvos no celular (banco Room) e continuam
lá depois de fechar o app. Também é possível **exportar e importar um backup em JSON**, por
exemplo para levar os hábitos para outro aparelho.

O app inteiro é feito em **Jetpack Compose** (sem layouts XML), roda em **uma única Activity**
e navega entre as telas com o **Navigation 3**.

> A primeira entrega (versão com Views/XML) foi retirada do código. Ela continua disponível no
> histórico do Git, na tag [`entrega-parcial`](../../tree/entrega-parcial).

## Pré-requisitos

- **Android Studio** recente, com suporte ao Android Gradle Plugin 9.2.
- **Android SDK 36.1**: o Android Studio oferece a instalação ao sincronizar o projeto.
- **JDK 21**: o Gradle baixa sozinho na primeira vez (configurado em `gradle/gradle-daemon-jvm.properties`).
- Um emulador ou celular com **Android 8.0 (API 26) ou superior**.

O projeto **não usa chaves de API, senhas nem arquivos `.env`**. Nada precisa ser configurado
além do que está no repositório.

## Como compilar e executar

### Pelo Android Studio
1. Clone o repositório e abra a pasta do projeto no Android Studio (`File > Open`).
2. Aguarde o **Gradle Sync** terminar. Na primeira vez ele baixa as dependências, o que pode levar alguns minutos.
3. Selecione a configuração **app** e um emulador ou celular.
4. Clique em **Run ▶**.

### Pelo terminal
```bash
./gradlew assembleDebug               # gera o APK em app/build/outputs/apk/debug/
./gradlew installDebug                # instala no emulador/celular conectado
./gradlew testDebugUnitTest           # testes unitários (no computador)
./gradlew connectedDebugAndroidTest   # testes no emulador/celular conectado
./gradlew lintDebug                   # análise estática do Android Lint
```
No Windows, use `gradlew.bat` no lugar de `./gradlew`.

> Atenção: os testes instrumentados apagam os hábitos salvos no aparelho onde rodam
> (o Gradle desinstala o app ao final). Depois deles, rode `./gradlew installDebug` de novo.

## Funcionalidades

1. **Lista de hábitos** ("Meus hábitos"): resumo do dia (quantos já foram feitos) e os hábitos em
   cards. O botão de cada card marca ou desmarca "feito hoje". Na primeira vez a lista está vazia
   e aparece o botão "Criar primeiro hábito".
2. **Criar ou editar hábito**: nome, descrição (opcional) e meta semanal escolhida de 1 a 7,
   com validação dos campos.
3. **Detalhe do hábito**: situação de hoje, meta da semana, editar e excluir.
4. **Backup dos hábitos** (menu **⋮** da lista):
   - **Exportar**: grava todos os hábitos em um arquivo `.json`, no local que o usuário escolher.
   - **Importar**: lê o arquivo e mostra uma **prévia** antes de gravar qualquer coisa. Cada
     hábito aparece como "Novo" ou "Já existe". A comparação é pelo nome, sem diferenciar
     maiúsculas e minúsculas e ignorando os espaços nas pontas.
   - **Adicionar** (padrão): grava só os hábitos novos e não altera nenhum hábito existente.
   - **Substituir tudo**: apaga os hábitos atuais e grava os do backup. Pede confirmação antes.
5. **Sobre o app** (menu **⋮** da lista): o que é o app, para que serve, versão, ano e autor.

### Cuidados com os dados no backup
- O arquivo é lido e **validado por inteiro antes** de qualquer gravação. Um arquivo inválido
  (JSON quebrado, versão desconhecida, nome vazio, meta fora de 1 a 7, data inválida) mostra
  uma mensagem explicando o problema e **não altera o banco**.
- A restauração é **transacional** (tudo ou nada): se algo falhar no meio, nenhum hábito é
  alterado. "Substituir tudo" usa um `@Transaction` do Room (apagar + inserir juntos).
- O app usa o **seletor de arquivos do Android** (Storage Access Framework), então não pede
  permissão de acesso ao armazenamento e só enxerga o arquivo escolhido pelo usuário.
- Arquivos maiores que 1 MB são recusados.

Exemplo de arquivo de backup:
```json
{
    "versao": 1,
    "geradoEm": "2026-12-05",
    "habitos": [
        { "nome": "Beber água", "descricao": "Garrafa por perto", "metaSemanal": 7, "ultimoDiaFeito": "2026-12-05" },
        { "nome": "Ler 20 minutos", "descricao": null, "metaSemanal": 5, "ultimoDiaFeito": null }
    ]
}
```

## Arquitetura

O app segue **MVVM** com **fluxo de dados unidirecional**:

```
Tela (Compose)  --evento (ex.: tocou em salvar)-->  ViewModel  -->  Repository  -->  Room / arquivo
      ^                                                 |
      +----------- StateFlow com o estado da tela ------+
```

- A tela só **mostra** o estado e **avisa** o ViewModel quando o usuário faz algo.
- O ViewModel guarda o estado em um `StateFlow`, que a tela lê com `collectAsStateWithLifecycle()`.
- Os estados de cada tela são `sealed interface` (ex.: `Carregando`, `Vazia`, `Conteudo`, `Erro`).
  Assim o `when` da tela é obrigado a tratar todos os casos.
- O Room devolve `Flow`, então quando um hábito muda no banco a lista se atualiza sozinha.
- As operações rodam em coroutines no `viewModelScope`, canceladas automaticamente quando a tela
  é fechada. Leitura e gravação de arquivo rodam em `Dispatchers.IO`, e a conversão do JSON em
  `Dispatchers.Default`.
- As dependências são criadas uma única vez na `RotinaApplication` e passadas aos ViewModels pelo
  construtor (injeção manual). Por isso os ViewModels podem ser testados no computador.

### Pacotes

```
app/src/main/java/com/example/rotina/
├── MainActivity              → única Activity: só chama setContent { Navegacao(...) }
├── RotinaApplication         → cria o banco e os repositories uma única vez
├── data/
│   ├── Habito                → data class do hábito (também é a tabela do Room)
│   ├── HabitoDao             → consultas do banco (inclui a transação de substituir tudo)
│   ├── RotinaDatabase        → banco Room
│   ├── HabitoRepository      → acesso aos hábitos usado pelos ViewModels
│   ├── ValidacaoHabito       → regras de validação (usadas no formulário e no backup)
│   └── backup/
│       ├── BackupModelos     → classes @Serializable do formato do arquivo
│       ├── BackupJson        → gera e lê o JSON (kotlinx.serialization) e valida o conteúdo
│       ├── ArquivosBackup    → lê/grava o arquivo escolhido (ContentResolver, em Dispatchers.IO)
│       └── BackupRepository  → exportar, ler a prévia e restaurar
└── ui/
    ├── navegacao/            → rotas (NavKey) e NavDisplay do Navigation 3
    ├── lista/                → tela "Meus hábitos" + ViewModel
    ├── detalhe/              → tela de detalhe + ViewModel
    ├── formulario/           → tela de criar/editar + ViewModel
    ├── backup/               → tela de backup + ViewModel
    ├── sobre/                → tela "Sobre o app" (conteúdo fixo, sem ViewModel)
    ├── componentes/          → cards, avatar, estados de carregando/vazio/erro
    └── tema/                 → cores (claro e escuro), formas e tipografia do Material 3
```

## Critérios da avaliação

| Critério | Onde está no projeto |
|---|---|
| **≥ 3 telas em Compose, sem XML** | 5 telas: [lista](app/src/main/java/com/example/rotina/ui/lista/ListaHabitosScreen.kt), [detalhe](app/src/main/java/com/example/rotina/ui/detalhe/DetalheHabitoScreen.kt), [formulário](app/src/main/java/com/example/rotina/ui/formulario/FormularioHabitoScreen.kt), [backup](app/src/main/java/com/example/rotina/ui/backup/BackupScreen.kt) e [sobre](app/src/main/java/com/example/rotina/ui/sobre/SobreScreen.kt). Não há nenhuma pasta `res/layout`. |
| **LazyColumn / LazyRow** | `LazyColumn` na [lista de hábitos](app/src/main/java/com/example/rotina/ui/lista/ListaHabitosScreen.kt) e na [prévia do backup](app/src/main/java/com/example/rotina/ui/backup/BackupScreen.kt) |
| **ViewModel** | Um por tela: `ListaHabitosViewModel`, `DetalheHabitoViewModel`, `FormularioHabitoViewModel`, `BackupViewModel`, cada um com estado em `StateFlow` |
| **Coroutines (operação assíncrona)** | `viewModelScope.launch` nos ViewModels, `Flow` do Room, `withContext(Dispatchers.IO)` em [ArquivosBackup](app/src/main/java/com/example/rotina/data/backup/ArquivosBackup.kt) e `withContext(Dispatchers.Default)` em [BackupRepository](app/src/main/java/com/example/rotina/data/backup/BackupRepository.kt) |
| **Feedback de carregando / erro / sucesso / vazio** | Lista: `Carregando`, `Vazia`, `Conteudo`, `Erro` (com "Tentar novamente"). Backup: `Processando`, `Sucesso`, `Erro`, `ArquivoVazio`. Detalhe e formulário mostram erros de gravação em Snackbar. |
| **Navigation 3 em uma única Activity** | [Rotas](app/src/main/java/com/example/rotina/ui/navegacao/Rotas.kt) (`NavKey`) e [Navegacao](app/src/main/java/com/example/rotina/ui/navegacao/Navegacao.kt) (`rememberNavBackStack` + `NavDisplay`). O [AndroidManifest](app/src/main/AndroidManifest.xml) declara só a `MainActivity`. |
| **Valores opcionais (`String?` / `Int?`)** | `descricao: String?` e `ultimoDiaFeito: Long?` em [Habito](app/src/main/java/com/example/rotina/data/Habito.kt), `FormularioRota(habitoId: Int?)` (nulo = criar, com valor = editar) e os erros `String?` da validação |
| **kotlinx.serialization (serializar e desserializar)** | [BackupJson](app/src/main/java/com/example/rotina/data/backup/BackupJson.kt) usa `encodeToString` na exportação e `decodeFromString` na importação, com as classes `@Serializable` de [BackupModelos](app/src/main/java/com/example/rotina/data/backup/BackupModelos.kt). As rotas também são `@Serializable`, para o back stack sobreviver à rotação. |

### Segurança e privacidade
- Nenhuma credencial, senha ou chave de API no código ou no histórico do Git. O `.gitignore`
  ignora `local.properties` e `secrets.properties`.
- O app não registra nada no Logcat: não há chamadas de `Log`, `println` ou `printStackTrace`.
  As mensagens de erro mostradas ao usuário não trazem detalhes técnicos nem o caminho dos arquivos.
- O app não pede nenhuma permissão. O acesso a arquivos é só pelo seletor do Android.

## Bibliotecas utilizadas

| Biblioteca | Para que é usada |
|---|---|
| **Jetpack Compose (BOM, UI, Material 3)** | Todas as telas, escritas em Kotlin |
| **Material Icons Core** | Ícones das telas |
| **Activity Compose** | `setContent` na `MainActivity` e seletor de arquivos (`rememberLauncherForActivityResult`) |
| **Core KTX** | Extensões do Android (ex.: `toUri()`) |
| **Lifecycle ViewModel Compose** | Cria os ViewModels dentro das telas Compose |
| **Lifecycle Runtime Compose** | Fornece o `collectAsStateWithLifecycle()` |
| **Navigation 3 (runtime e UI)** | Navegação entre as telas com rotas e back stack |
| **Lifecycle ViewModel Navigation3** | Dá a cada tela do Navigation 3 o seu próprio ViewModel |
| **Kotlinx Serialization JSON** | Arquivo de backup em JSON e rotas do back stack |
| **Room (runtime, ktx, compiler) + KSP** | Banco de dados local (SQLite). O KSP gera o código do Room na compilação. |
| **JUnit 4 e Kotlinx Coroutines Test** | Testes unitários, incluindo os ViewModels com coroutines |
| **Compose UI Test e AndroidX Test** | Testes que abrem o app no emulador e tocam nas telas |

## Testes

**Testes unitários** (`app/src/test/`, rodam no computador, sem emulador):

| Arquivo | O que verifica |
|---|---|
| `ValidacaoHabitoTest` | Nome obrigatório (3 a 40 caracteres), descrição até 120, meta de 1 a 7 |
| `HabitoRepositoryTest` | Criar, editar sem duplicar, marcar/desmarcar "feito hoje" e excluir |
| `ListaHabitosViewModelTest` | Estados de carregando, vazia, conteúdo e erro, e o botão "feito hoje" |
| `FormularioHabitoViewModelTest` | Erros de validação, dados salvos sem espaços extras, edição e falhas ao carregar/salvar |
| `DetalheHabitoViewModelTest` | Hábito não encontrado, erro, marcar como feito e excluir |
| `BackupJsonTest` | Gerar e ler o JSON (ida e volta), campos opcionais e rejeição de arquivos inválidos |
| `BackupRepositoryTest` | Exportar, prévia sem gravar, repetidos por nome, Adicionar, Substituir e falhas sem alterar o banco |
| `BackupViewModelTest` | Estados da tela de backup, confirmação obrigatória para substituir e mensagens de erro |

Esses testes usam *fakes* em memória (`FakeHabitoDao`, `FakeArquivosBackup`) no lugar do Room e
dos arquivos. Com eles é possível simular falhas de leitura e gravação.

**Testes instrumentados** (`app/src/androidTest/`, rodam no emulador ou celular):

| Arquivo | O que verifica |
|---|---|
| `HabitoDaoTest` | Consultas do Room de verdade (banco em memória) e a atomicidade das transações |
| `BackupComRoomTest` | Exportar e importar com o Room de verdade: Adicionar, Substituir e arquivo inválido sem alterar o banco |
| `FluxoHabitosTest` | Abre o app e percorre o fluxo lista vazia → validação → criar → feito hoje → detalhe → editar → excluir, além das telas de backup e "Sobre o app" pelo menu |

Para rodar: `./gradlew testDebugUnitTest` e `./gradlew connectedDebugAndroidTest` (com um emulador
ligado), ou clique com o botão direito na pasta `test`/`androidTest` > **Run Tests**.
