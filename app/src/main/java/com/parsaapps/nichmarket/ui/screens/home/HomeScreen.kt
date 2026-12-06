package com.parsaapps.nichmarket.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.align
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parsaapps.nichmarket.Graph
import com.parsaapps.nichmarket.data.model.Category
import com.parsaapps.nichmarket.ui.components.GradientHeader
import com.parsaapps.nichmarket.util.toPersian

class HomeViewModel : ViewModel() {
    val categories: List<Category> = Graph.repository.categories
    val purchasedSkus = Graph.userStore.purchasedSkus
}

@Composable
fun HomeScreen(onCategoryClick: (String) -> Unit) {
    val vm: HomeViewModel = viewModel()
    val purchased by vm.purchasedSkus.collectAsState(initial = emptySet())
    val unlockedCount = vm.categories.sumOf { c ->
        c.packages.count { it.isFree || it.sku in purchased }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Top(Arrangement.spacedBy(0.dp)),
        horizontalAlignment = Alignment.Start
    ) {
        GradientHeader(
            title = "نیچ مارکت",
            subtitle = "بانک سوالات و آزمون‌های Verwendung دستگاه‌های اجرایی"
        )
        Spacer(Modifier.height(24.dp))

        // Statistics row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Expanded(
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Text(
                    text = "${vm.categories.size.toPersian()} دسته",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Walk
                )
                Text(
                    text = "دسته‌بندی",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Expanded(
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Text(
                    text = "${vm.categories.sumOf { c -> c.packages.size }.toPersian()} بسته",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Walk
                )
                Text(
                    text = "کل بسته‌ها",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(24.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            item {
                GradientHeader(
                    title = "دسته‌بندی آزمون‌ها",
                    subtitle = "انتخاب زیر از لیست دسته‌بندی‌ها"
                )
            }
            Spacer(Modifier.height(8.dp))
            items(vm.categories, key = { it.id }) { category ->
                CategoryCardProfessional(
                    category = category,
                    unlocked = category.packages.any { it.isFree || it.sku in purchased },
                    onClick = { onCategoryClick(category.id) }
                )
            }
            Spacer(Modifier.height(24.dp))
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "🟢 ${unlockedCount.toPersian()} بسته فعال",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "آزمون‌های使用ی جدید مرتباً اضافه می‌شوند.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }
}

@Composable
private fun CategoryCardProfessional(
    category: Category,
    unlocked: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (unlocked) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spaceBetween
        ) {
            // Emoji icon box
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.CenterLeft),
                contentAlignment = Alignment.Center,
                style = if (unlocked) CardStyle.Unlocked
                else CardStyle.Locked
            ) {
                Text(
                    text = category.emoji,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            // Category info column
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .padding(16.dp, 0.dp, 12.dp, 0.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = category.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${category.packages.size.toPersian()} بسته",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${category.totalQuestions.toPersian()} سوال",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Arrow icon
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp).align(Alignment.CenterRight)
            )
        }
    }
}

private object CardStyle {
    val Unlocked = androidx.compose.material3.CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface
    )
    val Locked = androidx.compose.material3.CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    )
}