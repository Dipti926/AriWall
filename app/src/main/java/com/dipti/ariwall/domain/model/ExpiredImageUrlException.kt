package com.dipti.ariwall.domain.model

class ExpiredImageUrlException(
    val httpCode: Int,
    message: String = "Image URL expired (HTTP $httpCode)",
) : Exception(message)
