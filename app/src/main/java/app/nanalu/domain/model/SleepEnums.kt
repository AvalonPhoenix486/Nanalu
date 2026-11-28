package app.nanalu.domain.model

/** DATA_MODEL §5. DELETED não existe no MVP: a exclusão é efetiva. */
enum class SleepEpisodeStatus { ACTIVE, COMPLETED, INVALID }

/** Organização do registro, não determinação fisiológica. */
enum class SleepClassification { DAYTIME, NIGHTTIME, UNCLASSIFIED }

/**
 * Origem do dado: quem produziu o registro. No MVP somente MANUAL é utilizada;
 * os demais valores estão reservados para funcionalidades futuras e não devem ser gravados antes disso.
 */
enum class SleepSource { MANUAL, AUTOMATIC, IMPORTED, SYNCED }

/**
 * Modalidade de entrada: como o responsável lançou o episódio. Independente de [SleepSource] e de
 * `wakeConfirmedAtEnd`. Definida na criação e nunca alterada por edições.
 * - LIVE: iniciado no momento da ação do responsável (iniciar sono).
 * - RETROACTIVE: lançado posteriormente (registro retroativo).
 * Nunca deve ser inferida comparando createdAt com startedAt.
 */
enum class SleepEntryMode { LIVE, RETROACTIVE }
