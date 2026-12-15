package com.example.escanerpos.domain.model

data class LocalUser(val id: Long, val username: String, val fullName: String, val role: Role, val active: Boolean)

data class LocalProduct(
    val id: Long = 0, val barcode: String = "", val title: String = "", val category: String = "",
    val priceCents: Long = 0, val byWeight: Boolean = false, val stock: Double = 0.0, val trackStock: Boolean = true,
    val active: Boolean = true, val hasImage: Boolean = false, val description: String = "",
    val emoji: String = "", // sin foto: este emoji en vez de las iniciales
)

data class CutSummary(val salesCount: Int, val expectedCents: Long, val lastSaleId: Long)
data class CutRecord(val date: String, val userName: String, val expectedCents: Long, val countedCents: Long, val salesCount: Int)
