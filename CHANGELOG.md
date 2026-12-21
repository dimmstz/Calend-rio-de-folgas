# Changelog

Todas as mudanças relevantes do **Calendário de Folga** são documentadas neste arquivo, seguindo o formato [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e [Versionamento Semântico](https://semver.org/lang/pt-BR/).

## [1.0.0] - 2026-12-20

### Adicionado
- Aplicativo Android nativo **Calendário de Folga** em Kotlin, Jetpack Compose e Material Design 3.
- Calendário mensal interativo com marcação de **Folga (F)** por toque e **Feriado / Ajuste (H)** por toque longo ou botão de modo.
- Configuração rápida de mês/ano (com atalho **Hoje**), alternância de início da semana (**Seg a Dom** / **Dom a Sáb**) e indicador em tempo real da **Meta 5x2**.
- Motor de previsão inteligente para o próximo mês garantindo 2 folgas por semana, análise de padrão recente e limite de dias consecutivos na virada de mês.
- Estratégias de previsão: **Padrão detectado**, **Priorizar domingos**, **Folgas alternadas** e **Folga dobrada**, com alternância de variações e aplicação direta no mês seguinte.
- Cartão de resumo com contagem de folgas, próxima folga, limpeza do mês com confirmação e cópia/compartilhamento para WhatsApp.
- Tema Claro/Escuro alternável, tipografia **Inter** embarcada e persistência local offline com Room.
- Ícone adaptativo minimalista flat 3D com fundo azul `#246EEB` e mipmaps quadrados/redondos em todas as densidades.
- Testes unitários (`ForecastEngineTest`) cobrindo anos bissextos, virada dezembro → janeiro, meta 5x2, limite de dias seguidos e resumo de WhatsApp.
- Estrutura GitHub completa: workflows de CI e Release, categorias de release notes, Dependabot, templates de issue/PR, `README.md`, `CONTRIBUTING.md` e `CHANGELOG.md`.

### Alterado
- Textos da meta 5x2, dica do calendário e previsão simplificados para leitura rápida no celular.
