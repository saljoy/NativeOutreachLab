package com.midey.outreachlab.data

import java.util.UUID

data class Campaign(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)
