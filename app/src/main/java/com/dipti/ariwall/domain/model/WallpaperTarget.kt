package com.dipti.ariwall.domain.model

enum class WallpaperTarget(val label: String, val subtitle: String) {
    HOME("Home Screen", "Apply to your app launcher screen"),
    LOCK("Lock Screen", "Apply to your lock screen"),
    BOTH("Both Screens", "Apply to home and lock screens"),
}
