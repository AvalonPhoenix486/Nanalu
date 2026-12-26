package app.nanalu.domain.content

enum class ContentCategory { NEEDS, NAPS, CYCLES, SAFE_SLEEP, ABOUT }

data class ContentReference(val title: String, val source: String, val url: String)

/** Artigo educativo local (FR-036 a FR-040). Informação geral; não é orientação médica individual. */
data class EducationalArticle(
    val id: String,
    val title: String,
    val summary: String,
    val category: ContentCategory,
    val minAgeMonths: Int?,
    val maxAgeMonths: Int?,
    val paragraphs: List<String>,
    val references: List<ContentReference>,
) {
    /** Sem faixa etária definida, o artigo vale para todas as idades. */
    fun appliesTo(ageMonths: Int?): Boolean =
        ageMonths == null || ((minAgeMonths ?: 0) <= ageMonths && ageMonths <= (maxAgeMonths ?: Int.MAX_VALUE))
}

private val AASM_2016 = ContentReference(
    "Recommended Amount of Sleep for Pediatric Populations: A Consensus Statement of the American Academy of Sleep Medicine",
    "Paruthi S. et al. Journal of Clinical Sleep Medicine, 2016",
    "https://doi.org/10.5664/jcsm.5866",
)
private val WHO_2019 = ContentReference(
    "Guidelines on Physical Activity, Sedentary Behaviour and Sleep for Children Under 5 Years of Age",
    "Organização Mundial da Saúde, 2019",
    "https://www.who.int/publications/i/item/9789241550536",
)
private val NSF = ContentReference(
    "Sleep Duration Recommendations",
    "National Sleep Foundation",
    "https://www.sleepfoundation.org/how-sleep-works/how-much-sleep-do-we-really-need",
)
private val PAAVONEN_2026 = ContentReference(
    "Circadian rhythm maturation in infancy: a large-scale analysis of sleep-wake pattern development from 3 to 18 months based on longitudinal data",
    "Paavonen EJ, de Bie K. Sleep Medicine, 2026",
    "https://doi.org/10.1016/j.sleep.2026.109276",
)
private val WEBB_2024 = ContentReference(
    "Mapping the physiological changes in sleep regulation across infancy and young childhood",
    "Webb L, Phillips AJK, Roberts JA. PLOS Computational Biology, 2024",
    "https://doi.org/10.1371/journal.pcbi.1012541",
)
private val NEWTON_2024 = ContentReference(
    "Early nap cessation in young children as a correlate of language and psychosocial outcomes: Evidence from a large Canadian sample",
    "Newton AT et al. Sleep Health, 2024",
    "https://doi.org/10.1016/j.sleh.2023.11.010",
)
private val OCONNOR_2026 = ContentReference(
    "Sleep and infant development in the first year",
    "O'Connor C et al. Pediatric Research, 2026",
    "https://doi.org/10.1038/s41390-026-04780-4",
)
private val SADEH_2017 = ContentReference(
    "Sleep Disturbances in Newborns",
    "Sadeh A et al. Children, 2017",
    "https://doi.org/10.3390/children4100090",
)

// Referência de sono seguro: não consta nos documentos científicos do projeto que estavam disponíveis na
// implementação; deve ser conferida contra SCIENTIFIC_REFERENCES.md antes da distribuição (ver MVP_IMPLEMENTATION_PLAN).
private val AAP_2022 = ContentReference(
    "Sleep-Related Infant Deaths: Updated 2022 Recommendations for Reducing Infant Deaths in the Sleep Environment",
    "Moon RY et al. (Task Force on Sudden Infant Death Syndrome). Pediatrics, 2022",
    "https://doi.org/10.1542/peds.2022-057990",
)

const val EMERGENCY_NOTE =
    "Se a criança apresentar dificuldade para respirar, coloração azulada ou acinzentada, ou não responder, " +
        "procure atendimento de emergência imediatamente. O Nanalu não diagnostica nem avalia essas situações."

object ContentCatalog {
    val articles: List<EducationalArticle> = listOf(
        EducationalArticle(
            id = "limites",
            title = "O que o Nanalu faz e o que não faz",
            summary = "Um aplicativo para organizar registros de sono, não um dispositivo médico.",
            category = ContentCategory.ABOUT,
            minAgeMonths = null,
            maxAgeMonths = null,
            paragraphs = listOf(
                "O Nanalu organiza os registros de sono que você faz e calcula totais e médias a partir deles.",
                "Ele não é um dispositivo médico. Não diagnostica doenças ou distúrbios do sono, não detecta apneia, " +
                    "não previne a síndrome da morte súbita infantil (SMSI) e não garante a segurança da criança durante o sono.",
                "As informações educativas são gerais e não substituem a avaliação de um profissional de saúde que conheça a criança.",
                "Médias e faixas de referência descrevem populações. Cada criança tem o seu ritmo, e um dia diferente do habitual não indica problema.",
                "O aplicativo só conhece o que você registra. Um intervalo sem registro não quer dizer que a criança estava acordada, " +
                    "nem que não dormiu.",
            ),
            references = emptyList(),
        ),
        EducationalArticle(
            id = "como-calculamos",
            title = "Como o Nanalu calcula",
            summary = "Duração, totais do dia, sobreposições e o que ainda está em validação.",
            category = ContentCategory.ABOUT,
            minAgeMonths = null,
            maxAgeMonths = null,
            paragraphs = listOf(
                "A duração de um episódio é a diferença entre o início e o término registrados.",
                "Episódios que passam da meia-noite são divididos entre os dois dias apenas nas somas diárias. O registro continua sendo um só.",
                "Quando dois registros se sobrepõem, o tempo repetido é contado uma única vez no total do dia. O Nanalu não salva registros sobrepostos: ele pede que você ajuste os horários.",
                "Dias sem registro aparecem como \"sem registros\", nunca como zero hora de sono.",
                "A classificação em sono diurno ou noturno é uma organização feita por você, não uma medida do sono da criança.",
                "A estimativa da próxima soneca é experimental e ainda está em validação científica. Por isso, por enquanto, o aplicativo não mostra horários estimados.",
            ),
            references = emptyList(),
        ),
        EducationalArticle(
            id = "janelas-de-vigilia",
            title = "Como o Nanalu trata janelas de vigília",
            summary = "Por que o aplicativo não usa uma tabela fixa de horários acordados.",
            category = ContentCategory.ABOUT,
            minAgeMonths = null,
            maxAgeMonths = null,
            paragraphs = listOf(
                "Janela de vigília é o intervalo em que a criança fica acordada entre dois sonos. Tabelas com esses valores são comuns em conteúdos para pais, " +
                    "mas variam entre as fontes e nem sempre têm validação científica sólida.",
                "O Nanalu não usa uma tabela fixa. Quando a estimativa da próxima soneca for disponibilizada, ela partirá do histórico da própria criança.",
                "Um intervalo entre dois registros não é, por si só, tempo acordado. O aplicativo só considera como vigília o intervalo que começa em um despertar " +
                    "que você confirmou ter observado.",
            ),
            references = emptyList(),
        ),
        EducationalArticle(
            id = "necessidades-0-3-meses",
            title = "De 0 a 3 meses: sono em vários episódios",
            summary = "Referências de horas por dia e por que não se espera uma noite contínua.",
            category = ContentCategory.NEEDS,
            minAgeMonths = 0,
            maxAgeMonths = 3,
            paragraphs = listOf(
                "Nos primeiros meses, o sono se distribui em vários episódios ao longo do dia e da noite, e a diferença entre dia e noite ainda está amadurecendo.",
                "A Organização Mundial da Saúde e a National Sleep Foundation apresentam, como referência, cerca de 14 a 17 horas de sono por dia nessa fase.",
                "A American Academy of Sleep Medicine (AASM) não estabelece uma recomendação para menores de 4 meses, por causa da grande variação entre os bebês e da falta de evidências para definir uma faixa.",
                "Essas faixas são referências de população, não metas. Não se espera um período contínuo de sono noturno.",
            ),
            references = listOf(WHO_2019, NSF, AASM_2016),
        ),
        EducationalArticle(
            id = "necessidades-4-12-meses",
            title = "De 4 a 12 meses: 12 a 16 horas",
            summary = "A faixa recomendada pela AASM, incluindo as sonecas.",
            category = ContentCategory.NEEDS,
            minAgeMonths = 4,
            maxAgeMonths = 12,
            paragraphs = listOf(
                "A AASM recomenda, para bebês de 4 a 12 meses, de 12 a 16 horas de sono em 24 horas, incluindo as sonecas.",
                "É uma faixa associada a bons resultados de saúde em populações, não uma quantidade obrigatória a cada dia. Um dia diferente, isoladamente, não indica problema.",
                "Duas crianças com o mesmo total de sono podem ter organizações bem diferentes entre dia e noite.",
            ),
            references = listOf(AASM_2016, WHO_2019),
        ),
        EducationalArticle(
            id = "necessidades-1-3-anos",
            title = "De 1 a 3 anos: 11 a 14 horas",
            summary = "A faixa de 1 a 2 anos e a mudança de categoria de referência aos 3 anos.",
            category = ContentCategory.NEEDS,
            minAgeMonths = 12,
            maxAgeMonths = 36,
            paragraphs = listOf(
                "Para crianças de 1 a 2 anos, a AASM recomenda de 11 a 14 horas de sono em 24 horas, incluindo as sonecas. Essa referência vale até os 35 meses completos.",
                "A partir dos 36 meses completos, a categoria de referência da AASM passa a ser a de 3 a 5 anos, de 10 a 13 horas.",
                "Essa mudança de categoria é apenas de referência. Ela não representa uma mudança súbita no sono da criança.",
            ),
            references = listOf(AASM_2016, WHO_2019),
        ),
        EducationalArticle(
            id = "sonecas-ao-longo-do-tempo",
            title = "Como as sonecas mudam com o tempo",
            summary = "O número de sonecas diminui aos poucos, e a idade em que isso acontece varia.",
            category = ContentCategory.NAPS,
            minAgeMonths = 0,
            maxAgeMonths = 36,
            paragraphs = listOf(
                "Com o crescimento, o número de sonecas diminui gradualmente e as que permanecem tendem a ficar mais longas. A idade em que isso acontece varia bastante entre as crianças.",
                "Um estudo longitudinal de 2026 (Paavonen e de Bie), com registros feitos por responsáveis em um aplicativo, descreveu uma média de cerca de 3,9 sonecas por dia aos 3 meses e cerca de 1,0 aos 18 meses. " +
                    "Os autores observaram que as sonecas restantes compensam parte do sono diurno perdido, e que a passagem de duas para uma soneca é especialmente variável.",
                "Limites do estudo: os dados vêm de um aplicativo, a amostra não representa todas as crianças, a associação não é uma regra para cada criança e um dos autores trabalhava na empresa do aplicativo usado na coleta.",
                "Estudos de modelagem (Webb e colegas, 2024) sugerem que essas mudanças acompanham o amadurecimento dos mecanismos que regulam sono e vigília. Esse estudo usou dados de poucas crianças e não é uma tabela de idades.",
            ),
            references = listOf(PAAVONEN_2026, WEBB_2024),
        ),
        EducationalArticle(
            id = "transicao-e-um-processo",
            title = "Transição de sonecas: um processo, não um dia",
            summary = "Por que um único dia sem soneca não indica mudança.",
            category = ContentCategory.NAPS,
            minAgeMonths = 6,
            maxAgeMonths = 36,
            paragraphs = listOf(
                "Uma criança pode deixar de fazer uma soneca em um dia por motivos como mudança de rotina, passeio, ambiente diferente, desconforto ou horário de despertar. Isso não mostra uma mudança permanente.",
                "Mudanças de padrão costumam aparecer como períodos em que o padrão antigo e o novo se alternam, ao longo de semanas.",
                "Não existe uma idade obrigatória para passar de duas para uma soneca, nem para deixar de cochilar. Estudos indicam que a maioria das crianças deixa de fazer sonecas entre aproximadamente 2 e 5 anos.",
                "Um estudo observacional de 2024 (Newton e colegas) encontrou associações entre o abandono precoce das sonecas e indicadores de linguagem e de funcionamento psicossocial. Associação não prova causa, e o Nanalu não recomenda retirar sonecas.",
            ),
            references = listOf(NEWTON_2024, PAAVONEN_2026),
        ),
        EducationalArticle(
            id = "ciclos-e-despertares",
            title = "Ciclos de sono, sono ativo e despertares",
            summary = "Movimentos e sons durante o sono nem sempre significam que a criança acordou.",
            category = ContentCategory.CYCLES,
            minAgeMonths = 0,
            maxAgeMonths = 36,
            paragraphs = listOf(
                "Durante o sono, o corpo passa por estados diferentes. Nos primeiros meses há muito sono ativo: o bebê pode mexer braços e pernas, fazer caretas, sugar e emitir pequenos sons sem estar acordado.",
                "Uma revisão de 2026 descreve ciclos de sono de cerca de 60 minutos no primeiro ano de vida, que se alongam em direção a cerca de 90 minutos na primeira infância. São referências gerais, não relógios exatos.",
                "Por isso, um som ou um movimento não significa necessariamente que a criança acordou. O Nanalu não tenta identificar despertares por som ou movimento: o despertar só é registrado quando você informa.",
                EMERGENCY_NOTE,
            ),
            references = listOf(OCONNOR_2026, SADEH_2017),
        ),
        EducationalArticle(
            id = "sono-seguro",
            title = "Sono seguro",
            summary = "O ambiente de sono vem antes de qualquer aplicativo.",
            category = ContentCategory.SAFE_SLEEP,
            minAgeMonths = 0,
            maxAgeMonths = 12,
            paragraphs = listOf(
                "O Nanalu não previne a síndrome da morte súbita infantil (SMSI) e não substitui a supervisão de quem cuida da criança. A segurança do ambiente de sono é independente do aplicativo.",
                "A Academia Americana de Pediatria (2022) recomenda, para reduzir o risco de mortes relacionadas ao sono de bebês: colocar o bebê para dormir de barriga para cima, em uma superfície firme e plana própria para dormir, " +
                    "sem travesseiros, cobertores soltos, protetores ou brinquedos; evitar o superaquecimento; e compartilhar o quarto, mas não a cama, com o bebê.",
                "Sofás, poltronas e superfícies macias não devem ser usados para o bebê dormir.",
                "Em caso de dúvida sobre o ambiente de sono do seu bebê, converse com o pediatra.",
                EMERGENCY_NOTE,
            ),
            references = listOf(AAP_2022),
        ),
    )

    fun byId(id: String): EducationalArticle? = articles.firstOrNull { it.id == id }
}
