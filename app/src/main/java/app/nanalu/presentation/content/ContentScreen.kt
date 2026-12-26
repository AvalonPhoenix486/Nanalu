package app.nanalu.presentation.content

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nanalu.R
import app.nanalu.domain.content.ContentCatalog
import app.nanalu.domain.content.ContentCategory
import app.nanalu.domain.content.EMERGENCY_NOTE
import app.nanalu.domain.content.EducationalArticle

@Composable
fun ContentRoute(viewModel: ContentViewModel, onOpenArticle: (String) -> Unit) {
    val age by viewModel.ageMonths.collectAsStateWithLifecycle()
    ContentScreen(age, onOpenArticle)
}

private fun categoryLabel(category: ContentCategory): Int = when (category) {
    ContentCategory.NEEDS -> R.string.category_needs
    ContentCategory.NAPS -> R.string.category_naps
    ContentCategory.CYCLES -> R.string.category_cycles
    ContentCategory.SAFE_SLEEP -> R.string.category_safe_sleep
    ContentCategory.ABOUT -> R.string.category_about
}

@Composable
fun ContentScreen(ageMonths: Int?, onOpenArticle: (String) -> Unit) {
    var selected by remember { mutableStateOf<ContentCategory?>(null) }
    val articles = ContentCatalog.articles
        .filter { selected == null || it.category == selected }
        .sortedByDescending { it.hasAgeRange() && it.appliesTo(ageMonths) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.nav_content), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.content_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selected == null, onClick = { selected = null }, label = { Text(stringResource(R.string.category_all)) })
                ContentCategory.entries.forEach {
                    FilterChip(selected = selected == it, onClick = { selected = it }, label = { Text(stringResource(categoryLabel(it))) })
                }
            }
            articles.forEach { article ->
                Surface(
                    Modifier.fillMaxWidth().clickable(onClickLabel = article.title) { onOpenArticle(article.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (ageMonths != null && article.hasAgeRange() && article.appliesTo(ageMonths)) {
                            Text(stringResource(R.string.content_for_age), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(article.title, style = MaterialTheme.typography.titleMedium)
                        Text(article.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun EducationalArticle.hasAgeRange() = minAgeMonths != null || maxAgeMonths != null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleScreen(articleId: String, onBack: () -> Unit) {
    val article = ContentCatalog.byId(articleId)
    val uriHandler = LocalUriHandler.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(article?.title ?: stringResource(R.string.nav_content), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) }
                },
            )
        },
    ) { inner ->
        if (article == null) {
            Text(stringResource(R.string.article_not_found), Modifier.padding(inner).padding(24.dp))
        } else {
            Column(
                Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                article.paragraphs.forEach { paragraph ->
                    if (paragraph == EMERGENCY_NOTE) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer) {
                            Text(paragraph, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        Text(paragraph, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (article.references.isNotEmpty()) {
                    Text(stringResource(R.string.article_references), style = MaterialTheme.typography.titleSmall)
                    article.references.forEach { ref ->
                        Column(Modifier.clickable(onClickLabel = ref.title) { uriHandler.openUri(ref.url) }) {
                            Text(ref.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text(ref.source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    stringResource(R.string.article_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
