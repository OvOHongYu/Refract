package com.refract.study.core.media

import com.refract.study.core.model.AsrRuntimeConfig
import com.refract.study.core.network.AsrClient
import java.io.File

interface AsrProvider {
    suspend fun transcribe(config: AsrRuntimeConfig, file: File, mime: String): String
}

class OpenAiCompatibleAsrProvider(
    private val client: AsrClient,
) : AsrProvider {
    override suspend fun transcribe(config: AsrRuntimeConfig, file: File, mime: String): String =
        client.transcribe(
            baseUrl = config.baseUrl,
            apiKey = config.apiKey,
            model = config.model,
            language = config.language,
            file = file,
            mime = mime,
        )
}
