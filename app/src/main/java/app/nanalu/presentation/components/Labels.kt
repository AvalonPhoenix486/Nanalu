package app.nanalu.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.nanalu.R
import app.nanalu.domain.model.SleepClassification

/** Rótulos da classificação: uma organização do registro, não uma medida do sono. */
@Composable
fun classificationLabel(classification: SleepClassification): String = stringResource(
    when (classification) {
        SleepClassification.DAYTIME -> R.string.class_daytime
        SleepClassification.NIGHTTIME -> R.string.class_nighttime
        SleepClassification.UNCLASSIFIED -> R.string.class_unclassified
    },
)
