# Plano de implementação do MVP

## 1. Objetivo

Estabelecer a sequência oficial de implementação do MVP do Nanalu, transformando os requisitos, regras, decisões arquiteturais e especificações existentes em entregas verificáveis.

O desenvolvimento deverá ser incremental. Cada etapa precisa produzir código funcional, testes e evidências.

## 2. Fase 0: preparação técnica

- Criar e configurar o repositório.
- Configurar o projeto Android nativo.
- Configurar Kotlin e Jetpack Compose.
- Configurar Gradle e dependências.
- Configurar Room, Coroutines e Flow.
- Configurar ViewModel e StateFlow.
- Configurar DataStore.
- Configurar testes automatizados.
- Definir versões e Android mínimo com base na avaliação de compatibilidade.
- Documentar comandos de compilação e execução.

Critério de conclusão: projeto compilando, testes básicos executando e estrutura arquitetural estabelecida.

## 3. Fase 1: fundação e persistência

- Implementar entidades do MVP.
- Implementar banco Room.
- Implementar DAOs e repositórios.
- Implementar conversões e validações.
- Implementar migrações e testes de persistência.
- Configurar armazenamento privado.
- Aplicar as regras de backup e transferência definidas na especificação de segurança.

Critério de conclusão: dados persistem corretamente e as operações básicas de armazenamento estão testadas.

## 4. Fase 2: perfil da criança

- Criar perfil.
- Permitir nome opcional.
- Exigir data de nascimento.
- Consultar e editar perfil.
- Excluir perfil e registros dependentes.
- Implementar confirmação de exclusão.

Critério de conclusão: ciclo completo de perfil funcional, persistente e testado.

## 5. Fase 3: registro manual do sono

- Iniciar episódio.
- Encerrar episódio.
- Registrar episódio retroativo.
- Registrar confirmação opcional de despertar no término.
- Validar cronologia.
- Detectar sobreposições.
- Corrigir episódios.
- Excluir episódios.
- Preservar estados e regras de integridade.

Critério de conclusão: registros manuais funcionais, inclusive após reinicialização do aplicativo.

## 6. Fase 4: regras temporais e classificação

- Calcular duração por diferença entre instantes.
- Tratar episódios que atravessam dias.
- Aplicar intervalos semiabertos.
- Evitar dupla contagem.
- Implementar classificação diurna e noturna conforme decisão documentada.
- Preservar distinção entre dados observados e derivados.

Critério de conclusão: regras temporais cobertas pelos testes pertinentes.

Observação: decisões ainda pendentes deverão ser resolvidas antes da implementação da regra específica, sem inventar comportamento silenciosamente.

## 7. Fase 5: histórico e painel

- Construir painel principal.
- Exibir episódio em andamento.
- Exibir resumo do dia.
- Exibir histórico.
- Permitir acesso à edição e exclusão.
- Exibir estados vazios, carregamento e erro.
- Implementar estatísticas básicas.

Critério de conclusão: usuário consegue registrar e consultar o sono sem depender de conexão com a internet.

## 8. Fase 6: estimativa inicial da próxima soneca

- Implementar elegibilidade dos registros.
- Separar primeira soneca e sonecas seguintes.
- Implementar avaliação de suficiência dos dados.
- Implementar método estatístico documentado.
- Permitir comparação experimental das janelas históricas.
- Exibir janela estimada e limitações.
- Abster-se quando não houver dados suficientes.
- Executar cenários ET-001 a ET-013.

Critério de conclusão: estimativa reproduzível, testada e claramente identificada como experimental, sem promessa de precisão.

Parâmetros ainda pendentes deverão ser definidos e registrados antes de serem tratados como definitivos.

## 9. Fase 7: conteúdo educativo

- Implementar conteúdo educativo inicial.
- Organizar conteúdo por faixa etária quando aplicável.
- Apresentar referências científicas.
- Incluir orientações de sono seguro.
- Exibir avisos de limites e caráter não médico do aplicativo.

Critério de conclusão: conteúdo acessível, compreensível e rastreável às fontes documentadas.

## 10. Fase 8: configurações e acabamento

- Implementar configurações essenciais.
- Implementar exclusão de todos os dados.
- Revisar acessibilidade.
- Revisar adaptação a diferentes dimensões de tela.
- Revisar estados de erro e recuperação.
- Revisar identidade visual e presença da mascote Luli.
- Otimizar desempenho sem comprometer integridade ou privacidade.

Critério de conclusão: MVP coerente, utilizável e visualmente consistente.

## 11. Fase 9: validação e preparação para distribuição

- Executar suíte automatizada.
- Executar testes em dispositivos ou emuladores compatíveis.
- Verificar comportamento offline.
- Verificar backup e transferência.
- Verificar exclusão e privacidade.
- Revisar permissões.
- Revisar textos e avisos.
- Verificar compilação de release.
- Documentar limitações conhecidas.
- Preparar checklist de distribuição.

Critério de conclusão: versão candidata com evidências de testes e pendências conhecidas documentadas.

## 12. Funcionalidades fora do MVP

Não implementar nesta sequência:
- Monitoramento acústico.
- Processamento de áudio.
- Sincronização em nuvem.
- Compartilhamento entre cuidadores.
- Múltiplos perfis.
- Exportação avançada.
- Integrações externas.
- Diagnósticos ou alertas clínicos.

Essas funcionalidades exigem especificações, avaliação de segurança, privacidade e viabilidade próprias.

## 13. Regras de execução

- Seguir os documentos vigentes do projeto.
- Consultar requisitos e regras antes de implementar funcionalidades.
- Não inventar decisões ausentes.
- Registrar decisões técnicas novas.
- Preferir alterações pequenas e verificáveis.
- Executar testes após mudanças relevantes.
- Corrigir regressões antes de avançar.
- Não substituir implementação por relatórios.
- Não declarar uma etapa concluída sem código e evidências.
- Manter o projeto compilável sempre que possível.
- Não implementar funcionalidades futuras antecipadamente.

## 14. Controle de progresso

Cada fase deverá registrar:
- Estado: não iniciada, em andamento, bloqueada ou concluída.
- Arquivos implementados.
- Requisitos atendidos.
- Testes executados.
- Evidências.
- Pendências.
- Decisões tomadas.

## 15. Resultado esperado

Ao final, o Nanalu deverá oferecer uma experiência Android offline para cadastro de uma criança, registro manual do sono, histórico, estatísticas básicas, estimativa experimental da próxima soneca e conteúdo educativo, respeitando as restrições científicas, técnicas, de segurança e privacidade estabelecidas.

## 16. Progresso da Fase 3 (registro manual do sono)

### Marco 1: sono em andamento (estado: implementado, aguardando validação no CI)
- **Requisitos atendidos:** FR-006 (iniciar), FR-007 (encerrar, com confirmação opcional de despertar), FR-016 e FR-019 (estado atual e ação rápida na tela Início, parcial), FR-015 parcial (um único episódio ativo por criança), RB-021 a RB-028 e FL-003, FL-004, FL-015.
- **Fora deste marco:** registro retroativo, edição e exclusão de episódios, detecção de sobreposição entre episódios concluídos, classificação diurna e noturna, histórico.
- **Esquema:** sem alteração; usa a versão 2 do banco.
- **Arquivos principais:** `SleepEpisode`, `SleepEpisodeRules`, `SleepEpisodeRepository`, `SleepEpisodeDao`, `RoomSleepEpisodeRepository`, `HomeViewModel`, `HomeScreen`.
- **Testes:** `RoomSleepEpisodeRepositoryTest` (Room real em JVM), `HomeSleepViewModelTest`, `SleepEpisodeTest`, `SleepEpisodePersistenceInstrumentedTest` (emulador). A execução é registrada pelo CI.
- **Pendências conhecidas:** a unicidade do episódio ativo é garantida pela transação de criação, sem índice único parcial no esquema; a morte forçada do processo não é simulada por teste automatizado (o teste instrumentado fecha e reabre o banco).

### Fases 4 a 8 (lote de implementação do restante do MVP)
Estado: implementado, **aguardando validação no CI**. Nenhum teste foi executado pelo autor da implementação.

**Fase 4: regras temporais e estatísticas**
- Implementado: intervalos semiabertos `[início, fim)`, união de intervalos sem dupla contagem, divisão por dia local (incluindo dias de 23 e 25 horas), totais diários e por classificação, médias que ignoram dias sem registro, detecção de sobreposição.
- Cobertura: CT-001 a CT-015 aplicáveis em `IntervalMathTest` e `SleepStatisticsTest`.
- **Pendente (documentado, não implementado):** regra automática de classificação diurna/noturna (SLEEP_CALCULATION_SPEC §36). A classificação é manual (padrão: sem classificação). Janela noturna configurável e limites de duração suspeita também ficam pendentes.

**Fase 5: painel e histórico**
- Implementado: resumo do dia e último episódio na tela Início; histórico diário com navegação de datas e resumo dos últimos 7 dias; registro retroativo; detalhes, edição e exclusão de episódios (tela única); estatísticas por período (7, 14 e 30 dias); estados de carregamento, vazio e erro; atualização automática por `Flow`.
- Decisão: sobreposição **bloqueia** o salvamento e lista os registros em conflito (RB-045); nada é alterado automaticamente.
- Os detalhes (SCR-022) e a edição (SCR-023) foram unificados em uma tela. As telas SCR-021, SCR-031, SCR-032 e SCR-033 (P1) não foram implementadas.

**Fase 6: estimativa da próxima soneca**
- Implementado: elegibilidade dos registros (despertar confirmado, contextos separados, sem sobreposição), avaliação de suficiência (contagens) e exibição transparente do estado.
- **A janela estimada NÃO é calculada.** O método, os critérios mínimos (intervalos, dias distintos, dispersão), o tratamento de valores extremos e o de registros retroativos estão pendentes (ESTIMATION_VALIDATION_PLAN §7). O aplicativo informa que a estimativa está em validação.
- Cenários ET: cobertos apenas ET-001, ET-006, ET-008, ET-009, ET-010 e ET-012. ET-002, ET-003, ET-004, ET-005, ET-007, ET-011 e ET-013 dependem dos critérios pendentes.

**Fase 7: conteúdo educativo**
- Implementado: catálogo local de 10 artigos por categoria e faixa etária, com referências e aviso de que a informação não substitui orientação profissional.
- **Pendente:** o artigo de sono seguro cita a AAP (2022), referência que não consta nos documentos científicos disponíveis na implementação e deve ser conferida contra `SCIENTIFIC_REFERENCES.md` antes da distribuição. Conteúdos sobre desenvolvimento e higiene do sono não foram escritos porque `CHILD_SLEEP_DEVELOPMENT.md` e `SLEEP_HYGIENE.md` não estavam disponíveis.

**Fase 8: configurações e acabamento**
- Implementado: preferência de formato de horário (DataStore), telas de Preferências, Privacidade e Sobre, exclusão de todos os dados (perfil, episódios e preferências, com a limpeza pós-exclusão já existente).
- **Pendente:** revisão de acessibilidade com leitor de tela e fonte ampliada, revisão em telas de tamanhos diferentes, medição de desempenho e consumo, validação visual da identidade e da Luli em aparelho. A compilação `release` e os testes em aparelho físico não foram executados.
