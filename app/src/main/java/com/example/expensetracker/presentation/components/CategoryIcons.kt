package com.example.expensetracker.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.ui.graphics.vector.ImageVector

/** Icon keys stored on categories (the old app stored an icon id but never showed it). */
object CategoryIcons {
    val all: List<Pair<String, ImageVector>> = listOf(
        "food" to Icons.Filled.Restaurant,
        "transport" to Icons.Filled.DirectionsCar,
        "utilities" to Icons.Filled.Bolt,
        "entertainment" to Icons.Filled.SportsEsports,
        "shopping" to Icons.Filled.ShoppingBag,
        "salary" to Icons.Filled.Payments,
        "health" to Icons.Filled.LocalHospital,
        "home" to Icons.Filled.Home,
        "cafe" to Icons.Filled.LocalCafe,
        "education" to Icons.Filled.School,
        "travel" to Icons.Filled.Flight,
        "gift" to Icons.Filled.CardGiftcard,
        "phone" to Icons.Filled.PhoneAndroid,
        "sport" to Icons.Filled.FitnessCenter,
        "pets" to Icons.Filled.Pets,
        "kids" to Icons.Filled.ChildCare,
        "clothes" to Icons.Filled.Checkroom,
        "beauty" to Icons.Filled.Spa,
        "savings" to Icons.Filled.Savings,
        "tag" to Icons.Filled.Sell,
        "other" to Icons.Filled.Category
    )

    fun forKey(key: String?): ImageVector = all.firstOrNull { it.first == key }?.second ?: Icons.Filled.Category
}
