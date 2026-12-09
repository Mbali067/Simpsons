package com.simpsonsstore.shared.api

import io.ktor.client.HttpClient

/** Platform HTTP client (OkHttp on both Android and desktop). */
expect fun createHttpClient(): HttpClient
