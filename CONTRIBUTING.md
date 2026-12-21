# Como contribuir

Obrigado por contribuir com o **Calendário de Folga**!

## Fluxo de branches

- `main`: branch estável.
- Crie branches descritivas a partir da `main`:
  - `feat/nome-do-recurso`
  - `fix/descricao-curta`
  - `chore/manutencao`

## Padrão de commits

Use [Conventional Commits](https://www.conventionalcommits.org/pt-br/v1.0.0/):

- `feat:` nova funcionalidade
- `fix:` correção de bug
- `ui:` ajuste visual ou de experiência
- `test:` adição ou ajuste de testes
- `docs:` documentação
- `ci:` workflows e automações
- `chore:` manutenção geral

## Antes de abrir um PR

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

## Publicação de tags e releases

1. Atualize `versionCode` e `versionName` em `app/build.gradle.kts`.
2. Registre as mudanças no `CHANGELOG.md`.
3. Crie e envie a tag no formato SemVer:

```bash
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```

O workflow `.github/workflows/release.yml` fará os testes, o build e a criação da GitHub Release automaticamente.
