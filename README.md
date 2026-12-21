# Calendário de Folga

Aplicativo Android nativo para gerenciamento e previsão inteligente de folgas na **escala 5x2**, construído com **Kotlin**, **Jetpack Compose** e **Material Design 3**.

---

## Recursos principais

- **Calendário mensal interativo**
  - Toque em um dia para alternar entre **Trabalho** e **Folga (F)**.
  - Pressione e segure (ou use o botão **Feriado**) para marcar **Feriado / Ajuste (H)**.
  - Navegação rápida entre meses e seletor de mês/ano, com atalho **Hoje**.
- **Configuração rápida e meta 5x2 em tempo real**
  - Alternância de início da semana: **Seg a Dom** ou **Dom a Sáb**.
  - Indicador ao vivo de quantas semanas têm exatamente **2 folgas**, sinalizando pendências ou excessos.
- **Previsão inteligente do próximo mês**
  - Garante 2 folgas por semana respeitando dias já marcados na virada de mês.
  - Analisa o padrão das últimas semanas marcadas e evita mais de 6 dias seguidos de trabalho.
  - Variações disponíveis: **Padrão detectado**, **Priorizar domingos**, **Folgas alternadas** e **Folga dobrada**.
  - Botões para recalcular variações e **aplicar a previsão como mês atual**.
- **Resumo e compartilhamento**
  - Contagem de folgas e próxima folga a partir de hoje.
  - Limpeza do mês com confirmação e cópia/compartilhamento de resumo pronto para **WhatsApp**.
- **Visual e offline-first**
  - Modo Claro e Modo Escuro com tipografia **Inter** embarcada.
  - Persistência 100% local e offline com **Room Database**.
  - Ícone adaptativo minimalista flat 3D.

---

## Stack e versões atuais

| Item | Valor |
| --- | --- |
| Nome do app | Calendário de Folga |
| `applicationId` | `com.dimm.calendariodefolga` |
| Versão (`versionName` / `versionCode`) | `1.0` / `1` |
| SDK mínimo / alvo / compilação | `minSdk 24` / `targetSdk 37` / `compileSdk 37` |
| Kotlin | `2.4.21` |
| Android Gradle Plugin | `9.1.1` |
| Gradle Wrapper | `9.3.1` |
| Compose BOM | `2026.06.01` |
| Room | `2.7.0` |
| KSP | `2.3.14` |
| Java bytecode target | `11` (execução do Gradle com JDK `21`) |

---

## Estrutura do projeto

```text
.
├── .github/
│   ├── workflows/
│   │   ├── ci.yml                # Testes unitários, Lint e build Debug em push/PR
│   │   └── release.yml           # Build de release e publicação automática por tag
│   ├── ISSUE_TEMPLATE/           # Templates de bug e sugestão
│   ├── PULL_REQUEST_TEMPLATE.md  # Checklist de PR
│   ├── dependabot.yml            # Atualizações semanais de Gradle e Actions
│   └── release.yml               # Categorias para release notes automáticas
├── app/
│   └── src/
│       ├── main/java/com/example/
│       │   ├── data/             # Repositório e banco local Room
│       │   ├── domain/           # Modelos de data (minSdk 24 safe) e ForecastEngine
│       │   ├── ui/               # ViewModel, tela adaptativa, componentes e tema
│       │   └── MainActivity.kt
│       └── test/java/com/example/
│           └── ForecastEngineTest.kt
├── CHANGELOG.md
├── CONTRIBUTING.md
└── README.md
```

---

## Como compilar e testar localmente

Pré-requisitos: **JDK 21** e **Android SDK 37**.

```bash
# Executar testes unitários da lógica 5x2 e Robolectric
./gradlew :app:testDebugUnitTest

# Executar verificação Android Lint
./gradlew :app:lintDebug

# Compilar APK de Debug
./gradlew :app:assembleDebug
```

> Nota: `debug.keystore.base64` contém apenas a chave pública padrão de **debug** (`androiddebugkey` / senha `android`) usada pelo CI. Nunca versione chaves de **release**. Caso `debug.keystore` não exista localmente, restaure com `base64 -d debug.keystore.base64 > debug.keystore`.

---

## Tags, Releases e Assinatura no GitHub

O repositório usa **Semantic Versioning** (`vMAJOR.MINOR.PATCH`).

### 1. Publicar uma nova release

```bash
git tag -a v1.0.0 -m "Release v1.0.0 — Calendário de Folga"
git push origin v1.0.0
```

Ao enviar uma tag no padrão `v*.*.*` (ou executar manualmente a action **Release Android** na aba *Actions*), o workflow:
1. Executa `./gradlew :app:testDebugUnitTest`.
2. Gera APK e AAB de **Release assinados** se os secrets abaixo estiverem configurados; caso contrário, gera o APK de **Debug** como fallback e publica na release com aviso nos logs.
3. Cria automaticamente a **GitHub Release** com notas geradas pelas categorias de `.github/release.yml`.

### 2. Secrets recomendados para Release assinada

Configure em **Settings → Secrets and variables → Actions**:

| Secret | Descrição |
| --- | --- |
| `KEYSTORE_BASE64` | Arquivo `.jks` da chave de upload codificado em Base64 (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Senha da keystore |
| `KEY_PASSWORD` | Senha da chave (`keyAlias = "upload"`) |

> Nunca faça commit de arquivos `.jks`, `.keystore` privados ou `.env`.

---

## Como contribuir

Consulte [`CONTRIBUTING.md`](CONTRIBUTING.md) para convenções de commits, branches, PRs e tags.
