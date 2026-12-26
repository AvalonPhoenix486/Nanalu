package app.nanalu.presentation.navigation

object Routes {
    const val EDIT_ARG = "edit"
    const val PROFILE_FORM_PATTERN = "profile_form?$EDIT_ARG={$EDIT_ARG}"

    fun profileForm(edit: Boolean) = "profile_form?$EDIT_ARG=$edit"

    const val EPISODE_ID_ARG = "id"
    const val EPISODE_FORM_PATTERN = "episode_form?$EPISODE_ID_ARG={$EPISODE_ID_ARG}"

    /** id nulo abre o registro retroativo; com id abre detalhes, edição e exclusão do episódio. */
    fun episodeForm(id: String?) = if (id == null) "episode_form" else "episode_form?$EPISODE_ID_ARG=$id"

    const val ARTICLE_ID_ARG = "articleId"
    const val ARTICLE_PATTERN = "article/{$ARTICLE_ID_ARG}"

    fun article(id: String) = "article/$id"

    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"
}
