package com.fajrchampions.domain.model

enum class AppTheme(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromValue(value: String?): AppTheme {
            return entries.firstOrNull { it.storageValue == value } ?: SYSTEM
        }
    }
}
