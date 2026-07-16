package io.agora.api.example.compose.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.agora.api.example.compose.model.Component
import io.agora.api.example.compose.model.Components
import io.agora.api.example.compose.model.Example
import io.agora.api.example.compose.ui.common.APIExampleScaffold
import io.agora.api.example.compose.ui.example.ExampleItem

@Composable
fun Home(
    components: List<Component>,
    onExampleClick: (example: Example, component: Component) -> Unit,
    onSettingClick: () -> Unit,
) {
    val ltr = LocalLayoutDirection.current
    APIExampleScaffold(
        topBarTitle = "Agora Compose Examples",
        showSettingIcon = true,
        onSettingClick = onSettingClick,
    ) { paddingValues ->
        val exampleCount = components.sumOf { it.examples.size }
        LazyColumn(
            modifier = Modifier.consumeWindowInsets(paddingValues),
            contentPadding = PaddingValues(
                start = paddingValues.calculateStartPadding(ltr) + ComponentPadding,
                top = paddingValues.calculateTopPadding() + ComponentPadding,
                end = paddingValues.calculateEndPadding(ltr) + ComponentPadding,
                bottom = paddingValues.calculateBottomPadding() + ComponentPadding
            )
        ) {
            item {
                HomeSummary(
                    componentCount = components.size,
                    exampleCount = exampleCount
                )
                Spacer(modifier = Modifier.height(SectionSpacing))
            }
            components.forEach { component ->
                item {
                    SectionHeader(
                        title = component.name,
                        count = component.examples.size
                    )
                    Spacer(modifier = Modifier.height(SectionHeaderBottomPadding))
                }
                items(component.examples) { example ->
                    ExampleItem(
                        example = example,
                        onClick = { onExampleClick(example, component) }
                    )
                    Spacer(modifier = Modifier.height(ExampleItemPadding))
                }
            }

        }
    }
}

@Composable
private fun HomeSummary(
    componentCount: Int,
    exampleCount: Int
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 0.dp
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Build real-time Android experiences",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$exampleCount Compose samples across $componentCount groups",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private val ComponentPadding = 16.dp
private val ExampleItemPadding = 8.dp
private val SectionSpacing = 20.dp
private val SectionHeaderBottomPadding = 10.dp

@Preview(
    name = "Home",
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
private fun HomePreview() {
    MaterialTheme {
        Home(
            components = Components,
            onExampleClick = { _, _ -> },
            onSettingClick = {}
        )
    }
}
