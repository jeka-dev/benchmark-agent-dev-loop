package com.example.flashcards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    review: Review,
    onShowAnswer: () -> Unit,
    onKnown: () -> Unit,
    onAgain: () -> Unit,
    onBackToList: () -> Unit,
) {
    val card = review.current

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        bottomBar = {
            Row(
                modifier = Modifier
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    )
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (card == null) {
                    Button(onBackToList, Modifier.weight(1f)) {
                        Text(stringResource(R.string.back_to_the_list))
                    }
                } else if (review.isAnswerShown) {
                    OutlinedButton(onAgain, Modifier.weight(1f)) {
                        Text(stringResource(R.string.again))
                    }
                    Button(onKnown, Modifier.weight(1f)) {
                        Text(stringResource(R.string.known))
                    }
                } else {
                    Button(onShowAnswer, Modifier.weight(1f)) {
                        Text(stringResource(R.string.show_answer))
                    }
                }
            }
        },
    ) { insets ->
        // Each card starts scrolled to its top.
        key(review.index) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(insets)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (card == null) {
                    Text(review.summary, style = MaterialTheme.typography.headlineSmall)
                } else {
                    Text(review.positionLabel, style = MaterialTheme.typography.titleMedium)
                    Text(card.question, style = MaterialTheme.typography.headlineSmall)
                    if (review.isAnswerShown) {
                        HorizontalDivider(Modifier.fillMaxWidth())
                        Text(card.answer, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
    }
}
